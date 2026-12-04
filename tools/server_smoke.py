#!/usr/bin/env python3
"""Start a real dedicated server through Agility, join it with a headless client and check the example server mod."""
import argparse
import json
from pathlib import Path
import queue
import shutil
import socket
import struct
import subprocess
import threading
import time
import uuid

ROOT = Path(__file__).resolve().parents[1]
PROTOCOLS = {
    "1.21": {"protocol": 767, "known_packs": 0x0E, "play_keep_alive": 38, "play_ping": 53, "system_chat": 108,
             "play_disconnect": 29, "keep_alive_reply": 24, "pong": 39, "chat_command": 4},
    "1.21.1": {"protocol": 767, "known_packs": 0x0E, "play_keep_alive": 38, "play_ping": 53, "system_chat": 108,
               "play_disconnect": 29, "keep_alive_reply": 24, "pong": 39, "chat_command": 4},
    "1.21.2": {"protocol": 768, "known_packs": 0x0E, "play_keep_alive": 39, "play_ping": 55, "system_chat": 115,
               "play_disconnect": 29, "keep_alive_reply": 26, "pong": 41, "chat_command": 5},
    "1.21.3": {"protocol": 768, "known_packs": 0x0E, "play_keep_alive": 39, "play_ping": 55, "system_chat": 115,
               "play_disconnect": 29, "keep_alive_reply": 26, "pong": 41, "chat_command": 5},
    "1.21.4": {"protocol": 769, "known_packs": 0x0E, "play_keep_alive": 39, "play_ping": 55, "system_chat": 115,
               "play_disconnect": 29, "keep_alive_reply": 26, "pong": 43, "chat_command": 5},
    "1.21.5": {"protocol": 770, "known_packs": 0x0E, "play_keep_alive": 38, "play_ping": 54, "system_chat": 114,
               "play_disconnect": 28, "keep_alive_reply": 26, "pong": 43, "chat_command": 5},
    "1.21.6": {"protocol": 771, "known_packs": 0x0E, "play_keep_alive": 38, "play_ping": 54, "system_chat": 114,
               "play_disconnect": 28, "keep_alive_reply": 27, "pong": 44, "chat_command": 6},
    "1.21.7": {"protocol": 772, "known_packs": 0x0E, "play_keep_alive": 38, "play_ping": 54, "system_chat": 114,
               "play_disconnect": 28, "keep_alive_reply": 27, "pong": 44, "chat_command": 6},
    "1.21.8": {"protocol": 772, "known_packs": 0x0E, "play_keep_alive": 38, "play_ping": 54, "system_chat": 114,
               "play_disconnect": 28, "keep_alive_reply": 27, "pong": 44, "chat_command": 6},
    "1.21.9": {"protocol": 773, "known_packs": 0x0E, "play_keep_alive": 43, "play_ping": 59, "system_chat": 119,
               "play_disconnect": 32, "keep_alive_reply": 27, "pong": 44, "chat_command": 6},
    "1.21.10": {"protocol": 773, "known_packs": 0x0E, "play_keep_alive": 43, "play_ping": 59, "system_chat": 119,
                "play_disconnect": 32, "keep_alive_reply": 27, "pong": 44, "chat_command": 6},
    "1.21.11": {"protocol": 774, "known_packs": 0x0E, "play_keep_alive": 43, "play_ping": 59, "system_chat": 119,
                "play_disconnect": 32, "keep_alive_reply": 27, "pong": 44, "chat_command": 6},
    "26.1": {"protocol": 775, "known_packs": 0x0E, "play_keep_alive": 44, "play_ping": 61, "system_chat": 121,
             "play_disconnect": 32, "keep_alive_reply": 28, "pong": 45, "chat_command": 7},
    "26.1.1": {"protocol": 775, "known_packs": 0x0E, "play_keep_alive": 44, "play_ping": 61, "system_chat": 121,
               "play_disconnect": 32, "keep_alive_reply": 28, "pong": 45, "chat_command": 7},
    "26.1.2": {"protocol": 775, "known_packs": 0x0E, "play_keep_alive": 44, "play_ping": 61, "system_chat": 121,
               "play_disconnect": 32, "keep_alive_reply": 28, "pong": 45, "chat_command": 7},
    "26.2": {"protocol": 776, "known_packs": 0x0E, "play_keep_alive": 44, "play_ping": 61, "system_chat": 121,
             "play_disconnect": 32, "keep_alive_reply": 28, "pong": 45, "chat_command": 7},
    "26.3": {"protocol": 777, "known_packs": 0x0F, "play_keep_alive": 45, "play_ping": 62, "system_chat": 124,
             "play_disconnect": 32, "keep_alive_reply": 28, "pong": 45, "chat_command": 7},
}
LOGIN_HELLO, LOGIN_ACKNOWLEDGED = 0x00, 0x03
LOGIN_COMPRESSION, LOGIN_FINISHED, LOGIN_DISCONNECT = 0x03, 0x02, 0x00
CONFIG_FINISH, CONFIG_KEEP_ALIVE, CONFIG_PING, CONFIG_DISCONNECT = 0x03, 0x04, 0x05, 0x02
CONFIG_ACK_FINISH, CONFIG_KEEP_ALIVE_REPLY, CONFIG_PONG, CONFIG_KNOWN_PACKS_REPLY = 0x03, 0x04, 0x05, 0x07


def varint(value):
    out = bytearray()
    value &= 0xFFFFFFFF
    while True:
        byte = value & 0x7F
        value >>= 7
        out.append(byte | (0x80 if value else 0))
        if not value:
            return bytes(out)


def string(value):
    data = value.encode()
    return varint(len(data)) + data


class Connection:
    def __init__(self, port):
        self.socket = socket.create_connection(("127.0.0.1", port), timeout=30)
        self.buffer = b""

    def send(self, packet_id, payload=b""):
        body = varint(packet_id) + payload
        self.socket.sendall(varint(len(body)) + body)

    def read_varint_from(self, data, offset):
        value = shift = 0
        while True:
            byte = data[offset]
            offset += 1
            value |= (byte & 0x7F) << shift
            if not byte & 0x80:
                return value, offset
            shift += 7

    def receive(self):
        while True:
            try:
                length, offset = self.read_varint_from(self.buffer, 0)
                if len(self.buffer) >= offset + length:
                    body = self.buffer[offset:offset + length]
                    self.buffer = self.buffer[offset + length:]
                    packet_id, start = self.read_varint_from(body, 0)
                    return packet_id, body[start:]
            except IndexError:
                pass
            chunk = self.socket.recv(65536)
            if not chunk:
                raise ConnectionError("Server closed the connection")
            self.buffer += chunk

    def close(self):
        self.socket.close()


def join(port, name, command, seconds, ids):
    connection = Connection(port)
    connection.send(0x00, varint(ids["protocol"]) + string("127.0.0.1") + struct.pack(">H", port) + varint(2))
    connection.send(LOGIN_HELLO, string(name) + uuid.uuid3(uuid.NAMESPACE_OID, name).bytes)
    while True:
        packet_id, payload = connection.receive()
        if packet_id == LOGIN_DISCONNECT:
            raise RuntimeError(f"Login rejected: {payload[:200]!r}")
        if packet_id == LOGIN_COMPRESSION:
            raise RuntimeError("Disable network compression for the smoke server")
        if packet_id == LOGIN_FINISHED:
            connection.send(LOGIN_ACKNOWLEDGED)
            break
    while True:
        packet_id, payload = connection.receive()
        if packet_id == ids["known_packs"]:
            connection.send(CONFIG_KNOWN_PACKS_REPLY, varint(0))
        elif packet_id == CONFIG_KEEP_ALIVE:
            connection.send(CONFIG_KEEP_ALIVE_REPLY, payload)
        elif packet_id == CONFIG_PING:
            connection.send(CONFIG_PONG, payload)
        elif packet_id == CONFIG_DISCONNECT:
            raise RuntimeError(f"Configuration rejected: {payload[:200]!r}")
        elif packet_id == CONFIG_FINISH:
            connection.send(CONFIG_ACK_FINISH)
            break
    replies = []
    sent = False
    deadline = time.monotonic() + seconds
    connection.socket.settimeout(1)
    while time.monotonic() < deadline:
        try:
            packet_id, payload = connection.receive()
        except socket.timeout:
            continue
        if packet_id == ids["play_keep_alive"]:
            connection.send(ids["keep_alive_reply"], payload)
        elif packet_id == ids["play_ping"]:
            connection.send(ids["pong"], payload)
        elif packet_id == ids["system_chat"]:
            replies.append(payload)
        elif packet_id == ids["play_disconnect"]:
            raise RuntimeError(f"Disconnected in play: {payload[:200]!r}")
        if not sent and time.monotonic() > deadline - seconds + 2:
            connection.send(ids["chat_command"], string(command))
            sent = True
    connection.close()
    return b"\n".join(replies)


def free_port():
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        return probe.getsockname()[1]


class Server:
    def __init__(self, java, launcher, directory):
        self.lines = queue.Queue()
        self.log = []
        self.process = subprocess.Popen([str(java), "-Xmx2G", "-jar", str(launcher), "nogui"], cwd=directory,
                                        stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
        threading.Thread(target=self.pump, daemon=True).start()

    def pump(self):
        for line in self.process.stdout:
            self.lines.put(line.rstrip("\n"))
        self.lines.put(None)

    def wait_for(self, text, timeout, since=0):
        deadline = time.monotonic() + timeout
        for line in self.log[since:]:
            if text in line:
                return line
        while time.monotonic() < deadline:
            try:
                line = self.lines.get(timeout=max(0.1, deadline - time.monotonic()))
            except queue.Empty:
                break
            if line is None:
                raise RuntimeError(f"Server exited before printing {text!r}\n" + "\n".join(self.log[-40:]))
            self.log.append(line)
            print(line, flush=True)
            if text in line:
                return line
        raise RuntimeError(f"Timed out waiting for {text!r}\n" + "\n".join(self.log[-40:]))

    def command(self, text):
        self.process.stdin.write(text + "\n")
        self.process.stdin.flush()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java", default="java")
    parser.add_argument("--server-jar", type=Path, required=True)
    parser.add_argument("--launcher", type=Path, required=True)
    parser.add_argument("--mod", type=Path, required=True)
    parser.add_argument("--directory", type=Path, default=ROOT / "build/server-run")
    args = parser.parse_args()
    directory = args.directory
    if directory.exists():
        shutil.rmtree(directory)
    (directory / "agility/mods").mkdir(parents=True)
    shutil.copy2(args.server_jar, directory / "server.jar")
    shutil.copy2(args.mod, directory / "agility/mods")
    import zipfile
    with zipfile.ZipFile(args.server_jar) as bundle:
        version = bundle.read("META-INF/versions.list").decode().split("\t")[1]
    ids = PROTOCOLS[version]
    port = free_port()
    (directory / "eula.txt").write_text("eula=true\n")
    (directory / "server.properties").write_text("\n".join([
        "online-mode=false", "white-list=false", f"server-port={port}", "server-ip=127.0.0.1", "network-compression-threshold=-1",
        "level-type=minecraft\\:flat", "view-distance=2", "simulation-distance=2", "spawn-protection=0",
        "enable-rcon=false", "enable-query=false", "sync-chunk-writes=false", "motd=Agility smoke test", ""]))
    server = Server(args.java, args.launcher.resolve(), directory)
    try:
        server.wait_for(f"[Agility] Ready: 1 isolated mod(s), Minecraft {version} server", 120)
        server.wait_for("[Agility] Initialized agility_example_server", 300)
        server.wait_for("Done (", 300)
        replies = join(port, "AgilityBot", "agility from-player", 8, ids)
        server.wait_for("[Agility Server Example] AgilityBot joined in minecraft:overworld", 30)
        server.wait_for("[Agility Server Example] AgilityBot left", 30)
        if b"Welcome, AgilityBot" not in replies:
            raise RuntimeError(f"The join greeting did not reach the player: {replies[:400]!r}")
        if b"Agility mods: agility_example_server" not in replies or b"Arguments: from-player" not in replies:
            raise RuntimeError(f"/agility did not reply to the player: {replies[:400]!r}")
        print("[Smoke] Player command reply received", flush=True)
        server.command("agility from-console")
        server.wait_for("Agility mods: agility_example_server", 30)
        packets = server.wait_for(" packets", 30)
        if int(packets.rsplit("|", 1)[1].split()[0]) == 0:
            raise RuntimeError("Packet events did not observe the player's connection")
        server.wait_for("Arguments: from-console", 30)
        reload = len(server.log)
        server.command("reload")
        server.wait_for("Reloading!", 30, reload)
        server.wait_for(" advancements", 60, reload)
        server.command("agility after-reload")
        server.wait_for("Arguments: after-reload", 60)
        server.wait_for("[Agility Server Example] Tick 200, hook saw", 60)
        server.command("stop")
        server.wait_for("[Agility Server Example] Server stopping", 60)
        code = server.process.wait(timeout=120)
        while (line := server.lines.get()) is not None:
            server.log.append(line)
            print(line, flush=True)
        if code != 0:
            raise RuntimeError(f"Server exited with {code}")
    finally:
        if server.process.poll() is None:
            server.process.kill()
    report = json.loads((directory / "agility/profile.json").read_text())
    calls = {callback["name"]: callback["calls"] for callback in report["callbacks"]}
    expected = {"greet": 1, "farewell": 1, "command/agility": 3, "goodbye": 1}
    for name, count in expected.items():
        if calls.get(name) != count:
            raise RuntimeError(f"Expected {name} to run {count} time(s): {calls}")
    if not calls.get("report") or not calls.get("count-packets"):
        raise RuntimeError(f"The periodic server callback never ran: {calls}")
    if any(callback["failures"] for callback in report["callbacks"]):
        raise RuntimeError(f"Server callbacks failed: {report['callbacks']}")
    hooks = {hook["name"]: hook for hook in report.get("hooks", [])}
    ticks = hooks.get("count-ticks")
    if not ticks or ticks["calls"] < 200 or ticks["point"] != "HEAD" or not ticks["target"].startswith("net.minecraft.server.MinecraftServer."):
        raise RuntimeError(f"The server.tick hook was not profiled: {report.get('hooks')}")
    queue = report.get("taskQueue", {})
    if queue.get("budgetNanos") != 5_000_000:
        raise RuntimeError(f"The server task queue budget was not reported: {queue}")
    print(f"[Smoke] Minecraft {version} dedicated server passed: {report['ticks']} ticks, callbacks {calls}, "
          f"server.tick hook {ticks['calls']} calls, p99 {ticks['p99SampledNanos']} ns", flush=True)


if __name__ == "__main__":
    main()
