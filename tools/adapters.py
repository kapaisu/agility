#!/usr/bin/env python3
"""Generate the obfuscated Minecraft adapters from the official Mojang mappings."""
import argparse
import re
from pathlib import Path

from project import ROOT, GAME_VERSIONS

ADAPTERS = ROOT / "loader/src/main/resources/dev/agility/adapters"
PRIMITIVES = {"void": "V", "boolean": "Z", "byte": "B", "char": "C", "short": "S", "int": "I", "long": "J", "float": "F", "double": "D"}
MC = "net/minecraft/"
PACKET = f"L{MC}network/protocol/Packet;"
POSE = "Lcom/mojang/blaze3d/vertex/PoseStack;"
BUFFERS = f"L{MC}client/renderer/MultiBufferSource;"
ALLOCATOR = "Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;"
MATRIX = "Lorg/joml/Matrix4f;"


class Mappings:
    def __init__(self, path):
        self.classes = {}
        self.methods = {}
        owner = None
        for line in path.read_text(encoding="utf-8").splitlines():
            if not line.strip() or line.startswith("#"):
                continue
            if not line.startswith(" "):
                named, official = line.rstrip(":").split(" -> ")
                owner = named.replace(".", "/")
                self.classes[owner] = official.replace(".", "/")
                continue
            left, official = line.strip().split(" -> ")
            if "(" not in left:
                continue
            returns, signature = re.sub(r"^\d+:\d+:", "", left).split(" ", 1)
            name, arguments = signature.split("(", 1)
            descriptor = "(" + "".join(self.named_type(a) for a in arguments.rstrip(")").split(",") if a) + ")" + self.named_type(returns)
            self.methods[owner, name, descriptor] = official

    @staticmethod
    def named_type(source):
        base = source.replace("[]", "")
        element = PRIMITIVES.get(base) or "L" + base.replace(".", "/") + ";"
        return "[" * source.count("[]") + element

    def official_descriptor(self, descriptor):
        return re.sub(r"L([^;]+);", lambda match: "L" + self.classes.get(match.group(1), match.group(1)) + ";", descriptor)

    def method(self, owner, name, descriptor):
        try:
            return self.methods[owner, name, descriptor]
        except KeyError:
            raise SystemExit(f"Missing {owner}.{name}{descriptor}") from None


def patch(version):
    parts = version.split(".")
    return int(parts[2]) if len(parts) > 2 else 0


def client_spec(version):
    p = patch(version)
    classes = {"client": f"{MC}client/Minecraft", "keyboard": f"{MC}client/KeyboardHandler", "hud": f"{MC}client/gui/Gui",
               "title": f"{MC}client/gui/screens/TitleScreen", "graphics": f"{MC}client/gui/GuiGraphics",
               "font": f"{MC}client/gui/Font", "delta": f"{MC}client/DeltaTracker"}
    if p >= 9:
        classes["keyEvent"] = f"{MC}client/input/KeyEvent"
    graphics, font, delta = (f"L{classes[key]};" for key in ("graphics", "font", "delta"))
    camera = f"L{MC}client/Camera;"
    renderer = f"L{MC}client/renderer/GameRenderer;"
    light = f"L{MC}client/renderer/LightTexture;"
    slice_ = "Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z"
    world = (f"({delta}Z{camera}{renderer}{light}{MATRIX}{MATRIX})V" if p < 2
             else f"({ALLOCATOR}{delta}Z{camera}{renderer}{light}{MATRIX}{MATRIX})V" if p < 4
             else f"({ALLOCATOR}{delta}Z{camera}{renderer}{MATRIX}{MATRIX})V" if p < 6
             else f"({ALLOCATOR}{delta}Z{camera}{MATRIX}{MATRIX}{slice_})V" if p < 9
             else f"({ALLOCATOR}{delta}Z{camera}{MATRIX}{MATRIX}{MATRIX}{slice_})V")
    entity = f"L{MC}world/entity/Entity;"
    state = f"L{MC}client/renderer/entity/state/EntityRenderState;"
    entities = (("render", f"({entity}DDDFF{POSE}{BUFFERS}I)V", "1,0,2,4,6,10,11") if p < 2
                else ("render", f"({entity}DDDF{POSE}{BUFFERS}I)V", "1,0,2,4,6,9,10") if p < 5
                else ("render", f"({state}DDD{POSE}{BUFFERS}IL{MC}client/renderer/entity/EntityRenderer;)V", "1,0,2,4,6,8,9") if p < 9
                else ("submit", f"({state}L{MC}client/renderer/state/CameraRenderState;DDD{POSE}L{MC}client/renderer/SubmitNodeCollector;)V",
                      "1,2,3,5,7,9,10"))
    listener = "Lio/netty/channel/ChannelFutureListener;" if p >= 6 else f"L{MC}network/PacketSendListener;"
    classes |= {"connection": f"{MC}network/Connection", "levelRenderer": f"{MC}client/renderer/LevelRenderer",
                "entityDispatcher": f"{MC}client/renderer/entity/EntityRenderDispatcher",
                "player": f"{MC}client/player/AbstractClientPlayer",
                "playerSkin": f"{MC}client/resources/PlayerSkin" if p < 9 else f"{MC}world/entity/player/PlayerSkin"}
    methods = [
        ("tick", "client", "tick", "()V", False),
        ("frame", "client", "runTick", "(Z)V", False),
        ("keyPress", "keyboard", "keyPress", f"(JIL{classes['keyEvent']};)V" if p >= 9 else "(JIIII)V", True),
        ("render", "hud", "render", f"({graphics}{delta})V", False),
        ("drawString", "graphics", "drawString", f"({font}Ljava/lang/String;III){'V' if p >= 6 else 'I'}", True),
        ("packetSend", "connection", "send", f"({PACKET}{listener}Z)V", True),
        ("packetReceive", "connection", "channelRead0", f"(Lio/netty/channel/ChannelHandlerContext;{PACKET})V", True),
        ("worldRender", "levelRenderer", "renderLevel", world, True),
        ("entitySubmit", "entityDispatcher", *entities[:2], True),
        ("getSkin", "player", "getSkin", f"()L{classes['playerSkin']};", True),
    ]
    extra = {"worldRenderCameraSlot": "3" if p < 2 else "4", "entitySubmitSlots": entities[2]}
    checks = [("title", "render", f"({graphics}IIF)V", "render")]
    return classes, methods, extra, checks


def server_spec(version):
    classes = {"server": f"{MC}server/MinecraftServer", "playerList": f"{MC}server/players/PlayerList",
               "commands": f"{MC}commands/Commands", "connection": f"{MC}network/Connection"}
    player = f"L{MC}server/level/ServerPlayer;"
    listener = "Lio/netty/channel/ChannelFutureListener;" if patch(version) >= 6 else f"L{MC}network/PacketSendListener;"
    methods = [
        ("serverTick", "server", "tickServer", "(Ljava/util/function/BooleanSupplier;)V", True),
        ("serverStop", "server", "stopServer", "()V", True),
        ("placeNewPlayer", "playerList", "placeNewPlayer",
         f"(L{MC}network/Connection;{player}L{MC}server/network/CommonListenerCookie;)V", True),
        ("removePlayer", "playerList", "remove", f"({player})V", True),
        ("commandsInit", "commands", "<init>", f"(L{MC}commands/Commands$CommandSelection;L{MC}commands/CommandBuildContext;)V", True),
        ("packetSend", "connection", "send", f"({PACKET}{listener}Z)V", True),
        ("packetReceive", "connection", "channelRead0", f"(Lio/netty/channel/ChannelHandlerContext;{PACKET})V", True),
    ]
    return classes, methods, {}, []


def render(mappings, spec):
    classes, methods, extra, checks = spec
    official, named = {}, {}
    for key, name in classes.items():
        if name not in mappings.classes:
            raise SystemExit(f"Missing class {name}")
        official[key], named[key] = mappings.classes[name], name
    for key, owner, name, descriptor, described in methods:
        obfuscated = mappings.method(classes[owner], name, descriptor)
        if key != "commandsInit":
            official[key], named[key] = obfuscated, name
        if described:
            official[key + "Descriptor"], named[key + "Descriptor"] = mappings.official_descriptor(descriptor), descriptor
    for owner, name, descriptor, same in checks:
        if mappings.method(classes[owner], name, descriptor) != official[same]:
            raise SystemExit(f"{classes[owner]}.{name} no longer shares the {same} symbol")
    official |= extra
    lines = ["runtimeNamespace=official"]
    lines += [f"official.{key}={value}" for key, value in official.items()]
    lines += [f"named.{key}={value}" for key, value in named.items()]
    return "\n".join(lines) + "\n"


def generate(version):
    deps = ROOT / ".deps"
    client = render(Mappings(deps / f"minecraft-{version}-mappings.txt"), client_spec(version))
    server = render(Mappings(deps / f"minecraft-{version}-server-mappings.txt"), server_spec(version))
    return {f"{version}.properties": client, f"{version}-server.properties": server}


def obfuscated_versions():
    return [version for version in GAME_VERSIONS if version.startswith("1.")]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="Fail when a committed adapter differs from the mappings")
    args = parser.parse_args()
    stale = []
    for version in obfuscated_versions():
        for name, text in generate(version).items():
            target = ADAPTERS / name
            if args.check:
                if not target.is_file() or target.read_text(encoding="utf-8") != text:
                    stale.append(name)
            else:
                target.write_text(text, encoding="utf-8")
    if stale:
        raise SystemExit("Stale adapters: " + ", ".join(stale) + ". Run tools/adapters.py")


if __name__ == "__main__":
    main()
