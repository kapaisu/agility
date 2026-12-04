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
from tools.project import GAME_VERSIONS, MINECRAFT, MINECRAFT_VERSIONS, VERSION as AGILITY_VERSION

ROOT = Path(getattr(sys, "_MEIPASS", Path(__file__).resolve().parents[1]))
VERSION = MINECRAFT
LOADER_VERSION = AGILITY_VERSION
MANIFEST_SHA1 = GAME_VERSIONS[VERSION]["manifest"]
MANIFEST_URL = f"https://piston-meta.mojang.com/v1/packages/{MANIFEST_SHA1}/{VERSION}.json"
LOADER_JAR = ROOT / (f"lib/agility-loader-{LOADER_VERSION}.jar" if getattr(sys, "frozen", False)
                     else f"loader/build/libs/agility-loader-{LOADER_VERSION}.jar")
EXAMPLE_JAR = ROOT / f"example-mod/build/libs/agility-example-{LOADER_VERSION}.jar"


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
    for release in ("25", "21"):
        candidates.extend(sorted(Path("/usr/lib/jvm").glob(f"*{release}*/bin/java"), reverse=True))
    if platform_name() == "windows":
        for vendor in ("Eclipse Adoptium", "Microsoft", "Java", "Zulu", "BellSoft"):
            for release in ("25", "21"):
                candidates.extend(sorted((Path(os.environ.get("ProgramFiles", "C:/Program Files")) / vendor).glob(f"*{release}*/bin/java.exe"), reverse=True))
    for candidate in candidates:
        if candidate.is_file():
            return str(candidate)
    return "java"


JAVA_MAJORS = {}


def release_major(java):
    try:
        release = Path(shutil.which(java) or java).resolve().parent.parent / "release"
        text = release.read_text(encoding="utf-8")
    except OSError:
        return None
    match = re.search(r'^JAVA_VERSION="(?:1\.)?(\d+)', text, re.M)
    return int(match[1]) if match else None


def java_major(java):
    if java not in JAVA_MAJORS and (major := release_major(java)) is not None:
        JAVA_MAJORS[java] = major
    if java not in JAVA_MAJORS:
        try:
            result = run_external([java, "-version"], capture_output=True, text=True, timeout=10)
            match = re.search(r'version "(\d+)', result.stdout + result.stderr)
            JAVA_MAJORS[java] = int(match[1]) if result.returncode == 0 and match else None
        except (OSError, subprocess.TimeoutExpired):
            JAVA_MAJORS[java] = None
    return JAVA_MAJORS[java]


def java_candidates():
    executable = "java.exe" if platform_name() == "windows" else "java"
    candidates = []
    if os.environ.get("JAVA_HOME"):
        candidates.append(Path(os.environ["JAVA_HOME"]) / "bin" / executable)
    if shutil.which(executable):
        candidates.append(Path(shutil.which(executable)))
    candidates.extend(sorted(Path("/usr/lib/jvm").glob(f"*/bin/{executable}")))
    candidates.extend(sorted(Path("/Library/Java/JavaVirtualMachines").glob(f"*/Contents/Home/bin/{executable}")))
    if platform_name() == "windows":
        for vendor in ("Eclipse Adoptium", "Microsoft", "Java", "Zulu", "BellSoft"):
            candidates.extend(sorted((Path(os.environ.get("ProgramFiles", "C:/Program Files")) / vendor).glob(f"*/bin/{executable}")))
    unique = []
    for candidate in candidates:
        if candidate.is_file() and str(candidate.resolve()) not in {str(item.resolve()) for item in unique}:
            unique.append(candidate)
    return unique


def java_for(version, configured):
    required = GAME_VERSIONS[version]["java"]
    configured_major = java_major(configured)
    if configured_major is not None and configured_major >= required:
        return configured
    suitable = [(major, str(candidate)) for candidate in java_candidates()
                if (major := java_major(str(candidate))) is not None and major >= required]
    if not suitable:
        raise LaunchError(f"Minecraft {version} needs Java {required} or newer. Install it or choose it in Settings.")
    return min(suitable)[1]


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
    minecraft: str = MINECRAFT_VERSIONS[-1]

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
            raise LaunchError("Test name must contain 1 to 16 letters, numbers or underscores.")
        for name, minimum, maximum in (("memory_mb", 1024, 32768), ("width", 640, 7680),
                                       ("height", 480, 4320), ("profile_every", 0, 100000)):
            value = getattr(self, name)
            if type(value) is not int or not minimum <= value <= maximum:
                raise LaunchError(f"{name} must be between {minimum} and {maximum}.")
        if not isinstance(self.java, str) or not self.java.strip():
            raise LaunchError("Choose a Java executable in Settings.")
        if type(self.agility) is not bool or type(self.demo) is not bool:
            raise LaunchError("Invalid launch mode in settings.")
        if not isinstance(self.background, str) or type(self.background_dim) is not int or not 0 <= self.background_dim <= 90:
            raise LaunchError("Invalid background settings.")
        if self.account_mode not in ("local", "microsoft"):
            raise LaunchError("Invalid account mode.")
        if self.minecraft not in GAME_VERSIONS:
            raise LaunchError(f"Unsupported Minecraft version {self.minecraft}.")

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


class VerifiedFiles:
    def __init__(self, path):
        self.path = Path(path)
        self.lock = threading.Lock()
        self.changed = False
        try:
            entries = json.loads(self.path.read_text(encoding="utf-8"))
            self.entries = entries if isinstance(entries, dict) else {}
        except (OSError, ValueError):
            self.entries = {}

    def matches(self, path, spec):
        path = Path(path)
        try:
            stat = path.stat()
        except OSError:
            return False
        if "size" in spec and stat.st_size != spec["size"]:
            return False
        if self.known(path, spec, stat):
            return True
        if not matches(path, spec):
            return False
        self.record(path, spec)
        return True

    def known(self, path, spec, stat=None):
        try:
            stat = stat or os.stat(path)
        except OSError:
            return False
        if "size" in spec and stat.st_size != spec["size"]:
            return False
        with self.lock:
            return self.entries.get(os.fspath(path)) == [stat.st_size, stat.st_mtime_ns, spec["sha1"]]

    def record(self, path, spec):
        try:
            stat = Path(path).stat()
        except OSError:
            return
        with self.lock:
            self.entries[os.fspath(path)] = [stat.st_size, stat.st_mtime_ns, spec["sha1"]]
            self.changed = True

    def save(self):
        with self.lock:
            if not self.changed:
                return
            payload = json.dumps(self.entries, separators=(",", ":"))
            self.changed = False
        self.path.parent.mkdir(parents=True, exist_ok=True)
        temporary = self.path.with_suffix(".tmp")
        temporary.write_text(payload, encoding="utf-8")
        temporary.replace(self.path)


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
    def __init__(self, cancel=None, verified=None):
        self.cancel = cancel or threading.Event()
        self.verified = verified
        self.reused = 0
        self.downloaded = 0
        self._lock = threading.Lock()

    def check_cancelled(self):
        if self.cancel.is_set():
            raise Cancelled("Preparation cancelled.")

    def fetch(self, spec, destination, candidates=()):
        self.check_cancelled()
        destination = Path(destination)
        if self.verified.matches(destination, spec) if self.verified else matches(destination, spec):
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
                    if self.verified:
                        self.verified.record(destination, spec)
                    with self._lock:
                        self.reused += 1
                    return destination
            url = spec["url"]
            if urlparse(url).scheme != "https":
                raise LaunchError("Minecraft downloads must use HTTPS.")
            try:
                request = urllib.request.Request(url, headers={"User-Agent": f"AgilityDevelopment/{LOADER_VERSION}"})
                with urllib.request.urlopen(request, timeout=20) as response, temporary.open("wb") as output:
                    while chunk := response.read(1024 * 256):
                        self.check_cancelled()
                        output.write(chunk)
            except OSError as error:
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
            if self.verified:
                self.verified.record(destination, spec)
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
    def __init__(self, state, sources=None, version=VERSION):
        self.state = Path(state).expanduser().resolve()
        self.cache = self.state / "cache"
        self.sources = cache_roots() if sources is None else list(map(Path, sources))
        self.version = version

    @property
    def version(self):
        return self._version

    @version.setter
    def version(self, value):
        if value not in GAME_VERSIONS:
            raise LaunchError(f"Unsupported Minecraft version {value}.")
        self._version = value

    @property
    def game(self):
        return self.state / ("instance" if self.version == MINECRAFT else f"instance-{self.version}")

    @property
    def manifest_spec(self):
        sha1 = GAME_VERSIONS[self.version]["manifest"]
        return {"url": f"https://piston-meta.mojang.com/v1/packages/{sha1}/{self.version}.json", "sha1": sha1}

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
        verified = VerifiedFiles(self.cache / "verified.json")
        try:
            return self.download(progress, Downloader(cancel, verified))
        finally:
            verified.save()

    def download(self, progress, downloader):
        progress(0, 1, "Checking Minecraft version metadata")
        manifest_path = self.cache / f"versions/{self.version}/{self.version}.json"
        downloader.fetch(self.manifest_spec, manifest_path,
                         [source / f"versions/{self.version}/{self.version}.json" for source in self.sources])
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        if manifest.get("id") != self.version:
            raise LaunchError("Unexpected Minecraft version metadata.")
        artifacts = []
        client = manifest["downloads"]["client"]
        artifacts.append((client, self.cache / f"versions/{self.version}/client.jar",
                          [candidate for source in self.sources for candidate in (
                              source / f"versions/{self.version}/{self.version}.jar",
                              source / f"versions/{self.version}/client.jar",
                              source / f"libraries/com/mojang/minecraft/{self.version}/minecraft-{self.version}-client.jar")]))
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
        progress(0, 1, "Checking asset index")
        downloader.fetch(index, index_path, [source / f"assets/indexes/{index['id']}.json" for source in self.sources])
        asset_index = json.loads(index_path.read_text(encoding="utf-8"))
        unique = {}
        for asset in asset_index["objects"].values():
            digest = asset["hash"]
            if not re.fullmatch(r"[0-9a-f]{40}", digest):
                raise LaunchError("Invalid Minecraft asset hash.")
            unique[digest] = asset["size"]
        if downloader.verified:
            artifacts = [artifact for artifact in artifacts if not downloader.verified.known(artifact[1], artifact[0])]
        objects = os.path.join(self.cache, "assets", "objects")
        for digest, size in unique.items():
            spec = {"sha1": digest, "size": size}
            destination = os.path.join(objects, digest[:2], digest)
            if downloader.verified and downloader.verified.known(destination, spec):
                continue
            relative = f"objects/{digest[:2]}/{digest}"
            spec["url"] = f"https://resources.download.minecraft.net/{digest[:2]}/{digest}"
            artifacts.append((spec, Path(destination), [source / "assets" / relative for source in self.sources]))
        total = len(artifacts)
        progress(0, total, f"Verifying {total:,} game files")
        pool = ThreadPoolExecutor(max_workers=6, thread_name_prefix="agility-download")
        futures = []
        last_progress = 0.0
        try:
            futures = [pool.submit(downloader.fetch, *artifact) for artifact in artifacts]
            for done, future in enumerate(as_completed(futures), 1):
                future.result()
                now = time.monotonic()
                if now - last_progress > 0.08 or done == total:
                    progress(done, total, f"Game files {done:,} / {total:,}  |  reused {downloader.reused:,}  |  downloaded {downloader.downloaded:,}")
                    last_progress = now
        except BaseException:
            downloader.cancel.set()
            for future in futures:
                future.cancel()
            raise
        finally:
            pool.shutdown(wait=True, cancel_futures=True)
        progress(total, total, "Preparing the class cache")
        self.strip_signature()
        progress(total, total, "Minecraft is ready.")
        return manifest

    @property
    def unsigned_client(self):
        return self.cache / f"versions/{self.version}/client-unsigned.jar"

    def strip_signature(self):
        source = self.cache / f"versions/{self.version}/client.jar"
        target = self.unsigned_client
        if target.is_file() and target.stat().st_mtime_ns >= source.stat().st_mtime_ns:
            return
        temporary = target.with_suffix(".part")
        with zipfile.ZipFile(source) as signed, zipfile.ZipFile(temporary, "w", zipfile.ZIP_STORED) as unsigned:
            for entry in signed.infolist():
                name = entry.filename
                if name.startswith("META-INF/") and name.rsplit(".", 1)[-1] in ("SF", "RSA", "DSA", "EC"):
                    continue
                data = signed.read(entry)
                if name == "META-INF/MANIFEST.MF":
                    data = re.split(rb"\r?\n\r?\n", data, maxsplit=1)[0] + b"\r\n\r\n"
                unsigned.writestr(entry, data, compress_type=zipfile.ZIP_STORED)
        temporary.replace(target)

    def manifest(self):
        path = self.cache / f"versions/{self.version}/{self.version}.json"
        if not matches(path, {"sha1": self.manifest_spec["sha1"]}):
            raise LaunchError("Prepare the Minecraft game files first.")
        return json.loads(path.read_text(encoding="utf-8"))

    def plan(self, settings, manifest=None, validate_java=True, session=None):
        settings.validate()
        if settings.account_mode == "microsoft":
            if session is None:
                raise LaunchError("Sign in to Microsoft before launching.")
            session.validate()
        java = java_for(self.version, settings.java) if validate_java else settings.java
        manifest = manifest or self.manifest()
        self.initialize()
        native_dir = self.cache / "natives" / self.version
        native_dir.mkdir(parents=True, exist_ok=True)
        libraries = [safe_path(self.cache / "libraries", library["downloads"]["artifact"]["path"])
                     for library in manifest["libraries"] if allowed(library.get("rules"))]
        cached = self.unsigned_client.is_file()
        libraries.append(self.unsigned_client if cached else self.cache / f"versions/{self.version}/client.jar")
        missing = [str(path) for path in libraries if not path.is_file()]
        if missing:
            raise LaunchError("Missing game files; prepare again: " + ", ".join(missing[:3]))
        values = {
            "natives_directory": str(native_dir), "launcher_name": "Agility", "launcher_version": LOADER_VERSION,
            "classpath": os.pathsep.join(map(str, libraries)), "classpath_separator": os.pathsep,
            "library_directory": str(self.cache / "libraries"), "auth_player_name": settings.username,
            "version_name": f"agility-{self.version}" if settings.agility else self.version,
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
        if cached:
            archive = self.cache / "cds" / f"{self.version}-{'agility' if settings.agility else 'vanilla'}.jsa"
            archive.parent.mkdir(parents=True, exist_ok=True)
            if settings.agility:
                jvm += ["-XX:+UnlockDiagnosticVMOptions", "-XX:+AllowArchivingWithJavaAgent"]
            jvm += ["-XX:+AutoCreateSharedArchive", f"-XX:SharedArchiveFile={archive}", "-Xlog:cds=off"]
        jvm += expand_arguments(manifest["arguments"]["jvm"], values, features)
        config = ROOT / "tools/log4j2.xml"
        jvm += [f"-Dlog4j.configurationFile={config}", f"-Dagility.launcher.gameDir={self.game}"]
        if settings.agility:
            if not LOADER_JAR.is_file():
                raise LaunchError("Build the Agility loader first using python3 tools/build.py.")
            invalid = [mod["error"] for mod in self.list_mods() if mod["enabled"] and mod["error"]]
            if invalid:
                raise LaunchError("Fix or disable invalid mods before launching: " + "; ".join(invalid))
            stamp = self.game / "agility/inspected"
            key = self.inspection_key()
            if not stamp.is_file() or stamp.read_text(encoding="utf-8") != key:
                result = run_external([java, f"-Dagility.minecraft={self.version}", "-jar", str(LOADER_JAR), "inspect", str(self.mods)],
                                      capture_output=True, text=True, timeout=15)
                if result.returncode:
                    raise LaunchError("Mod validation failed:\n" + (result.stderr or result.stdout).strip())
                stamp.write_text(key, encoding="utf-8")
            jvm += [f"-javaagent:{LOADER_JAR}", f"-Dagility.gameDir={self.game}",
                    f"-Dagility.minecraft={self.version}", f"-Dagility.profileEvery={settings.profile_every}"]
        arguments = jvm + [manifest["mainClass"]] + expand_arguments(manifest["arguments"]["game"], values, features)
        return LaunchPlan(java, arguments, self.game)

    def inspection_key(self):
        digest = hashlib.sha256(f"{self.version}\0{LOADER_VERSION}".encode())
        for path in [LOADER_JAR, *sorted(path for path in self.mods.iterdir() if path.is_file() and path.name.endswith(".jar"))]:
            stat = path.stat()
            digest.update(f"\0{path.name}\0{stat.st_size}\0{stat.st_mtime_ns}".encode())
        return digest.hexdigest()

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
        if destination.exists() and read_mod(destination)["id"] != descriptor["id"]:
            raise LaunchError("A different mod uses the bundled mod's filename.")
        previous = [path for path in self.mods.iterdir() if path not in (destination, disabled) and path.is_file()
                    and (path.name.endswith(".jar") or path.name.endswith(".jar.disabled")) and self.mod_id(path) == descriptor["id"]]
        if any(path.name.endswith(".disabled") for path in previous) and not destination.exists():
            destination = disabled
        if destination.exists() and destination.read_bytes() == source.read_bytes():
            for path in previous:
                path.unlink()
            return destination
        handle, name = tempfile.mkstemp(prefix="bundled-", suffix=".part", dir=self.mods)
        os.close(handle)
        temporary = Path(name)
        try:
            shutil.copyfile(source, temporary)
            temporary.replace(destination)
        finally:
            temporary.unlink(missing_ok=True)
        for path in previous:
            path.unlink()
        return destination

    def refresh_bundled_mods(self, bundled):
        if not self.mods.exists():
            return []
        updated = []
        for source in map(Path, bundled):
            if not source.is_file():
                continue
            identifier = read_mod(source)["id"]
            current = [path for path in self.mods.iterdir() if path.is_file() and self.mod_id(path) == identifier]
            if not current:
                continue
            if (len(current) == 1 and current[0].name in (source.name, source.name + ".disabled")
                    and current[0].read_bytes() == source.read_bytes()):
                continue
            self.install_bundled_mod(source)
            updated.append(source.name)
        return updated

    @staticmethod
    def mod_id(path):
        try:
            return read_mod(path)["id"]
        except (LaunchError, OSError, zipfile.BadZipFile):
            return None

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
    if properties.get("environment") == "server":
        raise LaunchError(f"{properties['id']} is a server mod; install it on an Agility dedicated server.")
    if properties.get("api") != "1" or not properties.get("minecraft") or properties.get("environment") not in ("client", "*"):
        raise LaunchError(f"{properties['id']} must target Agility API 1 and the client.")
    if not properties.get("version") or not properties.get("entrypoint"):
        raise LaunchError(f"{properties['id']} has an incomplete mod descriptor.")
    if properties.get("namespace", "official") != "official":
        raise LaunchError(f"{properties['id']} is an unmapped development JAR; install the remapped runtime JAR.")
    return properties
