"""Headless Minecraft preparation and development launch planning."""
from concurrent.futures import ThreadPoolExecutor, as_completed
from contextlib import contextmanager
from dataclasses import asdict, dataclass, fields
import hashlib
import json
import os
from pathlib import Path
import platform
import re
import shutil
import subprocess
import sys
import tempfile
import threading
import time
import urllib.request
from urllib.parse import urlparse
import uuid
import zipfile
from tools.project import MINECRAFT, DEFAULT_MINECRAFT, JAVA_VERSION, VERSION as AGILITY_VERSION
from tools.targets import target

ROOT = Path(getattr(sys, "_MEIPASS", Path(__file__).resolve().parents[1]))
VERSION = MINECRAFT
LOADER_VERSION = AGILITY_VERSION
MANIFEST_SHA1 = target(VERSION)["metadataSha1"]
MANIFEST_URL = target(VERSION)["metadataUrl"]
LOADER_JAR = ROOT / (f"lib/agility-loader-{LOADER_VERSION}.jar" if getattr(sys, "frozen", False)
                     else f"loader/build/libs/agility-loader-{LOADER_VERSION}.jar")

if MINECRAFT != DEFAULT_MINECRAFT:
    LOADER_JAR = ROOT / f"build/targets/{MINECRAFT}/agility-loader-{LOADER_VERSION}.jar"


def default_state_dir():
    existing = ROOT / ".deps/game"
    if not getattr(sys, "frozen", False) and existing.is_dir():
        return existing
    if platform_name() == "windows":
        return Path(os.environ.get("LOCALAPPDATA") or Path.home() / "AppData/Local") / "Agility"
    return Path(os.environ.get("XDG_DATA_HOME") or Path.home() / ".local/share") / "agility"


def process_options():
    options = {"creationflags": subprocess.CREATE_NO_WINDOW} if os.name == "nt" else {"start_new_session": True}
    if getattr(sys, "frozen", False):
        environment = os.environ.copy()
        if "LD_LIBRARY_PATH_ORIG" in environment:
            environment["LD_LIBRARY_PATH"] = environment["LD_LIBRARY_PATH_ORIG"]
        else:
            environment.pop("LD_LIBRARY_PATH", None)
        bundle = Path(sys._MEIPASS).resolve()
        environment["PATH"] = os.pathsep.join(part for part in environment.get("PATH", "").split(os.pathsep)
                                               if part and not Path(part).resolve().is_relative_to(bundle))
        options["env"] = environment
    return options


_process_lock = threading.RLock()


@contextmanager
def external_library_path():
    if os.name != "nt" or not getattr(sys, "frozen", False):
        yield
        return
    import ctypes
    with _process_lock:
        kernel = ctypes.windll.kernel32
        kernel.SetDllDirectoryW.argtypes = (ctypes.c_wchar_p,)
        kernel.SetDllDirectoryW.restype = ctypes.c_int
        kernel.SetDllDirectoryW(None)
        try:
            yield
        finally:
            kernel.SetDllDirectoryW(str(sys._MEIPASS))


def spawn_external(arguments, **options):
    with external_library_path():
        return subprocess.Popen(arguments, **process_options(), **options)


def run_external(arguments, **options):
    with external_library_path():
        return subprocess.run(arguments, **process_options(), **options)


class LaunchError(Exception):
    """An error which can be presented directly in the launcher."""


class Cancelled(LaunchError):
    pass


def default_java():
    executable = "java.exe" if platform_name() == "windows" else "java"
    candidates = []
    if os.environ.get("JAVA_HOME"):
        candidates.append(Path(os.environ["JAVA_HOME"]) / "bin" / executable)
    candidates.append(Path(shutil.which(executable) or "/nonexistent"))
    candidates.extend(Path("/usr/lib/jvm").glob(f"*{JAVA_VERSION}*/bin/java"))
    if platform_name() == "windows":
        for vendor in ("Eclipse Adoptium", "Microsoft", "Java", "Zulu", "BellSoft"):
            candidates.extend(sorted((Path(os.environ.get("ProgramFiles", "C:/Program Files")) / vendor).glob(f"*{JAVA_VERSION}*/bin/java.exe"), reverse=True))
    for candidate in candidates:
        if candidate.is_file():
            return str(candidate)
    return "java"


@dataclass
class Settings:
    username: str = "AgilityDev"
    java: str = ""
    memory_mb: int = 4096
    width: int = 1280
    height: int = 720
    agility: bool = True
    profile_every: int = 64
    demo: bool = False
    background: str = ""
    background_dim: int = 45
    account_mode: str = "local"

    @classmethod
    def load(cls, state):
        path = Path(state) / "settings.json"
        try:
            data = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}
            if not isinstance(data, dict):
                raise ValueError("Settings must be a JSON object")
            value = cls(**{key: val for key, val in data.items() if key in {field.name for field in fields(cls)}})
            value.java = value.java or default_java()
            value.validate()
            return value
        except (OSError, ValueError, TypeError) as error:
            raise LaunchError(f"Cannot read {path}: {error}") from error

    def validate(self):
        if not isinstance(self.username, str) or not re.fullmatch(r"[A-Za-z0-9_]{1,16}", self.username):
            raise LaunchError("Test name must contain 1–16 letters, numbers or underscores.")
        for name, minimum, maximum in (("memory_mb", 1024, 32768), ("width", 640, 7680),
                                       ("height", 480, 4320), ("profile_every", 0, 100000)):
            value = getattr(self, name)
            if type(value) is not int or not minimum <= value <= maximum:
                raise LaunchError(f"{name} must be between {minimum} and {maximum}.")
        if not isinstance(self.java, str) or not self.java.strip():
            raise LaunchError("Choose a Java 21 executable in Settings.")
        if type(self.agility) is not bool or type(self.demo) is not bool:
            raise LaunchError("Invalid launch mode in settings.")
        if not isinstance(self.background, str) or type(self.background_dim) is not int or not 0 <= self.background_dim <= 90:
            raise LaunchError("Invalid background settings.")
        if self.account_mode not in ("local", "microsoft"):
            raise LaunchError("Invalid account mode.")

    def save(self, state):
        self.validate()
        state = Path(state)
        state.mkdir(parents=True, exist_ok=True)
        temporary = state / "settings.json.tmp"
        temporary.write_text(json.dumps(asdict(self), indent=2) + "\n", encoding="utf-8")
        temporary.replace(state / "settings.json")


def platform_name():
    return {"Linux": "linux", "Darwin": "osx", "Windows": "windows"}.get(platform.system(), "unsupported")


def allowed(rules=None, features=None, os_name=None, arch=None, os_version=None):
    """Mojang rules are ordered; the last matching rule determines inclusion."""
    if not rules:
        return True
    result = False
    features = features or {}
    for rule in rules:
        target = rule.get("os", {})
        if target.get("name", os_name or platform_name()) != (os_name or platform_name()):
            continue
        if "arch" in target and target["arch"] != (arch or platform.machine()):
            continue
        if "version" in target and re.search(target["version"], os_version or platform.version()) is None:
            continue
        if any(features.get(key, False) != value for key, value in rule.get("features", {}).items()):
            continue
        result = rule["action"] == "allow"
    return result


def safe_path(root, relative):
    root = Path(root).resolve()
    relative = Path(relative)
    result = (root / relative).resolve()
    if relative.is_absolute() or not result.is_relative_to(root) or result == root:
        raise LaunchError(f"Invalid artifact path: {relative}")
    return result


def matches(path, spec):
    path = Path(path)
    if not path.is_file() or ("size" in spec and path.stat().st_size != spec["size"]):
        return False
    with path.open("rb") as source:
        digest = hashlib.file_digest(source, "sha1").hexdigest()
    return digest == spec["sha1"]


def cache_roots():
    home = Path.home()
    candidates = [home / ".minecraft", home / ".local/share/PrismLauncher",
                  home / ".var/app/org.prismlauncher.PrismLauncher/data/PrismLauncher",
                  home / "Library/Application Support/minecraft",
                  home / "Library/Application Support/PrismLauncher"]
    if os.environ.get("APPDATA"):
        candidates += [Path(os.environ["APPDATA"]) / ".minecraft", Path(os.environ["APPDATA"]) / "PrismLauncher"]
    return [path for path in candidates if path.is_dir()]


class Downloader:
    def __init__(self, cancel=None):
        self.cancel = cancel or threading.Event()
        self.reused = 0
        self.downloaded = 0
        self._lock = threading.Lock()

    def check_cancelled(self):
        if self.cancel.is_set():
            raise Cancelled("Preparation cancelled.")

    def fetch(self, spec, destination, candidates=()):
        self.check_cancelled()
        destination = Path(destination)
        if matches(destination, spec):
            return destination
        destination.parent.mkdir(parents=True, exist_ok=True)
        handle, filename = tempfile.mkstemp(prefix=destination.name + "-", suffix=".part", dir=destination.parent)
        os.close(handle)
        temporary = Path(filename)
        try:
            for candidate in candidates:
                self.check_cancelled()
                if matches(candidate, spec):
                    temporary.unlink()
                    try:
                        os.link(candidate, temporary)
                    except OSError:
                        shutil.copyfile(candidate, temporary)
                    temporary.replace(destination)
                    with self._lock:
                        self.reused += 1
                    return destination
            url = spec["url"]
            if urlparse(url).scheme != "https":
                raise LaunchError("Minecraft downloads must use HTTPS.")
            try:
                request = urllib.request.Request(url, headers={"User-Agent": "AgilityDevelopment/0.1.0"})
                with urllib.request.urlopen(request, timeout=20) as response, temporary.open("wb") as output:
                    while chunk := response.read(1024 * 256):
                        self.check_cancelled()
                        output.write(chunk)
            except OSError as error:
                # curl can also use the host's proxy/certificate configuration, if urllib cannot.
                if not shutil.which("curl"):
                    raise LaunchError(f"Download failed: {url}: {error}") from error
                process = spawn_external(["curl", "--fail", "--location", "--silent", "--show-error",
                                            "--connect-timeout", "10", "--max-time", "120", "--retry", "2",
                                            "--output", str(temporary), url], stdout=subprocess.DEVNULL,
                                           stderr=subprocess.PIPE)
                try:
                    while process.poll() is None:
                        if self.cancel.wait(0.1):
                            process.terminate()
                            raise Cancelled("Preparation cancelled.")
                    stderr = process.communicate()[1].decode("utf-8", errors="replace")
                    if process.returncode:
                        raise LaunchError(f"Download failed: {url}\n{stderr.strip()}")
                finally:
                    if process.poll() is None:
                        process.kill()
                    process.wait()
            self.check_cancelled()
            if not matches(temporary, spec):
                raise LaunchError(f"Downloaded file failed its checksum: {destination.name}. Please prepare again.")
            temporary.replace(destination)
            with self._lock:
                self.downloaded += 1
            return destination
        finally:
            temporary.unlink(missing_ok=True)


def expand_arguments(arguments, values, features):
    output = []
    for item in arguments:
        if isinstance(item, dict):
            if not allowed(item.get("rules"), features):
                continue
            item = item["value"]
        for value in item if isinstance(item, list) else [item]:
            def replace(match):
                if match[1] not in values:
                    raise LaunchError(f"Unsupported Minecraft launch argument: {match[1]}")
                return str(values[match[1]])
            output.append(re.sub(r"\$\{([^}]+)\}", replace, value))
    return output


def offline_uuid(name):
    return uuid.UUID(bytes=hashlib.md5(f"OfflinePlayer:{name}".encode()).digest(), version=3).hex


def process_identity(pid):
    if os.name == "nt":
        import ctypes
        from ctypes import wintypes
        kernel = ctypes.WinDLL("kernel32", use_last_error=True)
        kernel.OpenProcess.argtypes = (wintypes.DWORD, wintypes.BOOL, wintypes.DWORD)
        kernel.OpenProcess.restype = wintypes.HANDLE
        kernel.CloseHandle.argtypes = (wintypes.HANDLE,)
        kernel.WaitForSingleObject.argtypes = (wintypes.HANDLE, wintypes.DWORD)
        kernel.WaitForSingleObject.restype = wintypes.DWORD
        kernel.GetProcessTimes.argtypes = (wintypes.HANDLE, *([ctypes.POINTER(wintypes.FILETIME)] * 4))
        kernel.GetProcessTimes.restype = wintypes.BOOL
        handle = kernel.OpenProcess(0x1000 | 0x100000, False, pid)
        if not handle:
            if ctypes.get_last_error() == 87:
                return None
            raise LaunchError("Cannot check the running Minecraft process. Close it before launching again.")
        try:
            status = kernel.WaitForSingleObject(handle, 0)
            if status == 0:
                return None
            created, exited, system, user = (wintypes.FILETIME() for _ in range(4))
            if status != 258 or not kernel.GetProcessTimes(handle, ctypes.byref(created), ctypes.byref(exited), ctypes.byref(system), ctypes.byref(user)):
                raise LaunchError("Cannot verify the running Minecraft process.")
            return str((created.dwHighDateTime << 32) | created.dwLowDateTime)
        finally:
            kernel.CloseHandle(handle)
    try:
        os.kill(pid, 0)
        stat = Path(f"/proc/{pid}/stat")
        if stat.exists():
            values = stat.read_text().rsplit(")", 1)[1].split()
            return None if values[0] == "Z" else values[19]
        return str(pid)
    except ProcessLookupError:
        return None
    except PermissionError as error:
        raise LaunchError("Cannot check the running Minecraft process.") from error


@dataclass
class LaunchPlan:
    program: str
    arguments: list
    game_dir: Path


class Installation:
    def __init__(self, state, sources=None):
        self.state = Path(state).expanduser().resolve()
        self.cache = self.state / "cache"
        self.game = self.state / "instance"
        self.sources = cache_roots() if sources is None else list(map(Path, sources))

    @property
    def mods(self):
        return self.game / "agility/mods"

    def initialize(self):
        self.mods.mkdir(parents=True, exist_ok=True)
        (self.state / "logs").mkdir(parents=True, exist_ok=True)
        options = self.game / "options.txt"
        if not options.exists():
            options.write_text("maxFps:120\nenableVsync:true\nrenderDistance:10\nsimulationDistance:8\n"
                               "fullscreen:false\nonboardAccessibility:false\n", encoding="utf-8")

    def running_pid(self):
        try:
            record = json.loads((self.state / "running.json").read_text())
            pid = record["pid"]
            if type(pid) is not int or pid <= 0:
                return None
            if "identity" in record and record["identity"] is None:
                return None
            identity = process_identity(pid)
            if identity is None or (record.get("identity") and record["identity"] != identity):
                return None
            if "identity" not in record:
                command = Path(f"/proc/{pid}/cmdline")
                if command.exists() and str(self.game).encode() not in command.read_bytes().split(b"\0"):
                    return None
            return pid
        except (OSError, KeyError, ValueError, TypeError):
            return None

    def spawn_game(self, plan, output):
        self.state.mkdir(parents=True, exist_ok=True)
        with (self.state / "launch.lock").open("a+b") as lock:
            try:
                if os.name == "nt":
                    import msvcrt
                    lock.write(b"\0")
                    lock.flush()
                    lock.seek(0)
                    msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
                else:
                    import fcntl
                    fcntl.flock(lock.fileno(), fcntl.LOCK_EX | fcntl.LOCK_NB)
            except OSError as error:
                raise LaunchError("Another launcher is starting this instance. Try again shortly.") from error
            pid = self.running_pid()
            if pid:
                raise LaunchError(f"Minecraft is already running in this test instance (PID {pid}). Close it before launching again.")
            process = spawn_external([plan.program, *plan.arguments], cwd=plan.game_dir,
                                     stdout=output, stderr=subprocess.STDOUT)
            try:
                marker = self.state / "running.json.tmp"
                marker.write_text(json.dumps({"pid": process.pid, "identity": process_identity(process.pid)}) + "\n")
                marker.replace(self.state / "running.json")
            except Exception:
                process.terminate()
                process.wait(timeout=5)
                raise
            return process

    def clear_running(self, pid):
        try:
            marker = self.state / "running.json"
            if json.loads(marker.read_text()).get("pid") == pid:
                marker.unlink()
        except (OSError, ValueError):
            pass

    def prepare(self, progress=lambda done, total, message: None, cancel=None):
        self.initialize()
        downloader = Downloader(cancel)
        progress(0, 1, "Checking Minecraft version metadata…")
        manifest_path = self.cache / f"versions/{VERSION}/{VERSION}.json"
        downloader.fetch({"url": MANIFEST_URL, "sha1": MANIFEST_SHA1}, manifest_path,
                         [source / f"versions/{VERSION}/{VERSION}.json" for source in self.sources])
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        if manifest.get("id") != VERSION:
            raise LaunchError("Unexpected Minecraft version metadata.")
        artifacts = []
        client = manifest["downloads"]["client"]
        artifacts.append((client, self.cache / f"versions/{VERSION}/client.jar",
                          [candidate for source in self.sources for candidate in (
                              source / f"versions/{VERSION}/{VERSION}.jar",
                              source / f"versions/{VERSION}/client.jar",
                              source / f"libraries/com/mojang/minecraft/{VERSION}/minecraft-{VERSION}-client.jar")]))
        for library in manifest["libraries"]:
            if allowed(library.get("rules")):
                spec = library["downloads"]["artifact"]
                artifacts.append((spec, safe_path(self.cache / "libraries", spec["path"]),
                                  [safe_path(source / "libraries", spec["path"]) for source in self.sources]))
        logging = manifest.get("logging", {}).get("client", {}).get("file")
        if logging:
            artifacts.append((logging, safe_path(self.cache / "assets/log_configs", logging["id"]),
                              [safe_path(source / "assets/log_configs", logging["id"]) for source in self.sources]))
        index = manifest["assetIndex"]
        index_path = safe_path(self.cache / "assets/indexes", index["id"] + ".json")
        progress(0, 1, "Checking asset index…")
        downloader.fetch(index, index_path, [source / f"assets/indexes/{index['id']}.json" for source in self.sources])
        asset_index = json.loads(index_path.read_text(encoding="utf-8"))
        unique = {}
        for asset in asset_index["objects"].values():
            digest = asset["hash"]
            if not re.fullmatch(r"[0-9a-f]{40}", digest):
                raise LaunchError("Invalid Minecraft asset hash.")
            unique[digest] = asset["size"]
        for digest, size in unique.items():
            relative = f"objects/{digest[:2]}/{digest}"
            spec = {"sha1": digest, "size": size, "url": f"https://resources.download.minecraft.net/{digest[:2]}/{digest}"}
            artifacts.append((spec, self.cache / "assets" / relative,
                              [source / "assets" / relative for source in self.sources]))
        total = len(artifacts)
        progress(0, total, f"Verifying {total:,} game files…")
        pool = ThreadPoolExecutor(max_workers=6, thread_name_prefix="agility-download")
        futures = []
        last_progress = 0.0
        try:
            futures = [pool.submit(downloader.fetch, *artifact) for artifact in artifacts]
            for done, future in enumerate(as_completed(futures), 1):
                future.result()
                now = time.monotonic()
                if now - last_progress > 0.08 or done == total:
                    progress(done, total, f"Game files {done:,} of {total:,}, reused {downloader.reused:,}, downloaded {downloader.downloaded:,}")
                    last_progress = now
        except BaseException:
            downloader.cancel.set()
            for future in futures:
                future.cancel()
            raise
        finally:
            pool.shutdown(wait=True, cancel_futures=True)
        progress(total, total, "Minecraft is ready.")
        return manifest

    def manifest(self):
        path = self.cache / f"versions/{VERSION}/{VERSION}.json"
        if not matches(path, {"sha1": MANIFEST_SHA1}):
            raise LaunchError("Prepare the Minecraft game files first.")
        return json.loads(path.read_text(encoding="utf-8"))

    def plan(self, settings, manifest=None, validate_java=True, session=None):
        settings.validate()
        if settings.account_mode == "microsoft":
            if session is None:
                raise LaunchError("Sign in to Microsoft before launching.")
            session.validate()
        if validate_java:
            try:
                result = run_external([settings.java, "-version"], capture_output=True, text=True, timeout=10)
            except (OSError, subprocess.TimeoutExpired) as error:
                raise LaunchError(f"Cannot run Java: {error}") from error
            version = re.search(r'version "(\d+)', result.stdout + result.stderr)
            if result.returncode or not version or int(version[1]) < JAVA_VERSION:
                raise LaunchError(f"Minecraft {VERSION} requires Java {JAVA_VERSION} or newer")
        manifest = manifest or self.manifest()
        self.initialize()
        native_dir = self.cache / "natives"
        native_dir.mkdir(parents=True, exist_ok=True)
        libraries = [safe_path(self.cache / "libraries", library["downloads"]["artifact"]["path"])
                     for library in manifest["libraries"] if allowed(library.get("rules"))]
        libraries.append(self.cache / f"versions/{VERSION}/client.jar")
        missing = [str(path) for path in libraries if not path.is_file()]
        if missing:
            raise LaunchError("Missing game files; prepare again: " + ", ".join(missing[:3]))
        values = {
            "natives_directory": str(native_dir), "launcher_name": "Agility", "launcher_version": LOADER_VERSION,
            "classpath": os.pathsep.join(map(str, libraries)), "classpath_separator": os.pathsep,
            "library_directory": str(self.cache / "libraries"), "auth_player_name": settings.username,
            "version_name": f"agility-{VERSION}" if settings.agility else VERSION,
            "game_directory": str(self.game), "assets_root": str(self.cache / "assets"),
            "assets_index_name": manifest["assetIndex"]["id"], "auth_uuid": offline_uuid(settings.username),
            "auth_access_token": "0", "clientid": "", "auth_xuid": "", "user_type": "legacy",
            "version_type": "local test", "resolution_width": settings.width, "resolution_height": settings.height,
        }
        if settings.account_mode == "microsoft":
            values.update(auth_player_name=session.name, auth_uuid=session.id,
                          auth_access_token=session.access_token, auth_xuid=session.xuid,
                          clientid=session.client_id, user_type="msa", version_type="release")
        features = {"is_demo_user": settings.demo, "has_custom_resolution": True}
        jvm = [f"-Xms512M", f"-Xmx{settings.memory_mb}M"]
        jvm += expand_arguments(manifest["arguments"]["jvm"], values, features)
        # Mojang's launcher config emits XML events for its own console. Use plain text here.
        config = ROOT / "tools/log4j2.xml"
        jvm += [f"-Dlog4j.configurationFile={config}", f"-Dagility.launcher.gameDir={self.game}"]
        if settings.agility:
            if not LOADER_JAR.is_file():
                raise LaunchError("Build the Agility loader first using python3 tools/build.py.")
            invalid = [mod["error"] for mod in self.list_mods() if mod["enabled"] and mod["error"]]
            if invalid:
                raise LaunchError("Fix or disable invalid mods before launching: " + "; ".join(invalid))
            result = run_external([settings.java, "-jar", str(LOADER_JAR), "inspect", str(self.mods)],
                                  capture_output=True, text=True, timeout=15)
            if result.returncode:
                raise LaunchError("Mod validation failed:\n" + (result.stderr or result.stdout).strip())
            jvm += [f"-javaagent:{LOADER_JAR}", f"-Dagility.gameDir={self.game}",
                    f"-Dagility.minecraft={VERSION}", f"-Dagility.profileEvery={settings.profile_every}"]
        arguments = jvm + [manifest["mainClass"]] + expand_arguments(manifest["arguments"]["game"], values, features)
        return LaunchPlan(settings.java, arguments, self.game)

    def list_mods(self):
        if not self.mods.exists():
            return []
        result = []
        for path in sorted(self.mods.iterdir()):
            if path.is_file() and (path.name.endswith(".jar") or path.name.endswith(".jar.disabled")):
                try:
                    metadata = read_mod(path)
                    error = ""
                except (OSError, ValueError, zipfile.BadZipFile, LaunchError) as exception:
                    metadata, error = {}, str(exception)
                result.append({"path": path, "id": metadata.get("id", path.name), "version": metadata.get("version", "unknown"),
                               "enabled": path.name.endswith(".jar"), "error": error})
        return result

    def import_mod(self, source):
        source = Path(source).resolve()
        read_mod(source)
        self.mods.mkdir(parents=True, exist_ok=True)
        destination = self.mods / source.name
        if not source.name.endswith(".jar"):
            raise LaunchError("Select a .jar mod file.")
        if destination.exists():
            if source.read_bytes() == destination.read_bytes():
                return destination
            raise LaunchError(f"A different mod named {source.name} is already installed.")
        shutil.copy2(source, destination)
        return destination

    def install_bundled_mod(self, source):
        """Update a bundled native mod atomically, preserving the player's enabled/disabled state."""
        source = Path(source)
        descriptor = read_mod(source)
        self.mods.mkdir(parents=True, exist_ok=True)
        destination = self.mods / source.name
        disabled = destination.with_name(destination.name + ".disabled")
        if disabled.exists():
            destination = disabled
        if destination.exists():
            if read_mod(destination)["id"] != descriptor["id"]:
                raise LaunchError("A different mod uses the bundled mod's filename.")
            if destination.read_bytes() == source.read_bytes():
                return destination
        handle, name = tempfile.mkstemp(prefix="bundled-", suffix=".part", dir=self.mods)
        os.close(handle)
        temporary = Path(name)
        try:
            shutil.copyfile(source, temporary)
            temporary.replace(destination)
        finally:
            temporary.unlink(missing_ok=True)
        return destination

    def toggle_mod(self, path):
        path = Path(path).resolve()
        if path.parent != self.mods.resolve():
            raise LaunchError("Select a mod inside this test instance.")
        if not (path.name.endswith(".jar") or path.name.endswith(".jar.disabled")):
            raise LaunchError("Select an Agility mod JAR.")
        destination = path.with_name(path.name[:-9] if path.name.endswith(".disabled") else path.name + ".disabled")
        if destination.exists():
            raise LaunchError("A file with the destination name already exists.")
        path.rename(destination)


def read_mod(path):
    with zipfile.ZipFile(path) as archive:
        try:
            data = archive.read("agility.mod.properties").decode("iso-8859-1")
        except KeyError as error:
            raise LaunchError(f"{Path(path).name} is not a native Agility mod.") from error
    properties = {}
    for line in data.splitlines():
        line = line.strip()
        if not line or line.startswith(("#", "!")):
            continue
        match = re.match(r"([^\s=:]+)\s*[=:]\s*(.*)", line)
        if match:
            properties[match[1]] = match[2].strip()
    if not re.fullmatch(r"[a-z][a-z0-9_-]{1,63}", properties.get("id", "")):
        raise LaunchError("Missing or invalid Agility mod ID.")
    if properties.get("api") != "1" or not properties.get("minecraft") or properties.get("environment") != "client":
        raise LaunchError(f"{properties['id']} must target Agility API 1 / Minecraft {VERSION} client.")
    if not properties.get("version") or not properties.get("entrypoint"):
        raise LaunchError(f"{properties['id']} has an incomplete mod descriptor.")
    if properties.get("namespace", "official") != "official":
        raise LaunchError(f"{properties['id']} is an unmapped development JAR; install the remapped runtime JAR.")
    return properties
