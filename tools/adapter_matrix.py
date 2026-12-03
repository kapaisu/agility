import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLASS_KEYS = ("client", "keyboard", "hud", "title", "graphics", "font", "keyEvent", "delta",
              "connection", "levelRenderer", "entityDispatcher")
PRIMITIVES = {"void": "V", "boolean": "Z", "byte": "B", "char": "C", "short": "S",
              "int": "I", "float": "F", "long": "J", "double": "D"}


def java_type(value):
    if value.endswith("[]"):
        return "[" + java_type(value[:-2])
    return PRIMITIVES.get(value, "L" + value.replace(".", "/") + ";")


def read_mappings(path):
    classes = {}
    methods = {}
    owner = None
    for line in Path(path).read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        if not line.startswith(" "):
            named, official = line[:-1].split(" -> ", 1)
            owner = named.replace(".", "/")
            classes[owner] = official.replace(".", "/")
            continue
        left, official = line.strip().split(" -> ", 1)
        left = re.sub(r"^\d+:\d+:", "", left)
        opening = left.find("(")
        if opening < 0:
            continue
        space = left.rfind(" ", 0, opening)
        return_type = left[:space].strip()
        name = left[space + 1:opening]
        arguments = left[opening + 1:left.find(")", opening)]
        descriptor = "(" + "".join(java_type(value.strip()) for value in arguments.split(",") if value.strip())
        descriptor += ")" + java_type(return_type)
        methods[(owner, name, descriptor)] = official
    return classes, methods


def map_descriptor(descriptor, classes):
    return re.sub(r"L([^;]+);", lambda match: "L" + classes.get(match.group(1), match.group(1)) + ";", descriptor)


def properties(path):
    result = {}
    for line in Path(path).read_text(encoding="utf-8").splitlines():
        if line and not line.startswith("#") and "=" in line:
            key, value = line.split("=", 1)
            result[key] = value
    return result


def camera_slot(descriptor, camera_name):
    arguments = re.findall(r"(\[*[BCDFIJSZ]|\[*L[^;]+;)", descriptor.split(")", 1)[0][1:])
    slot = 1
    for argument in arguments:
        if argument == "L" + camera_name + ";":
            return slot
        slot += 2 if argument in ("J", "D") else 1
    raise ValueError(f"World render descriptor does not contain camera type {camera_name}")


def generate(minecraft, destination):
    family26 = minecraft.startswith("26.")
    template_path = ROOT / "loader/src/main/resources/dev/agility/adapters" / ("26.3.properties" if family26 else "1.21.11.properties")
    values = properties(template_path)
    named = {key[6:]: value for key, value in values.items() if key.startswith("named.")}
    official = {}
    if family26:
        if minecraft.startswith("26.1"):
            named["hud"] = "net/minecraft/client/gui/Gui"
            named["worldRender"] = "renderLevel"
            named["worldRenderDescriptor"] = "(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lorg/joml/Matrix4fc;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;ZLnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;)V"
        elif minecraft == "26.2":
            named["worldRenderDescriptor"] = "(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lorg/joml/Matrix4fc;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"
        for key, value in named.items():
            official[key] = value
        for suffix in ("packetSendDescriptor", "packetReceiveDescriptor", "worldRenderDescriptor", "entitySubmitDescriptor"):
            official[suffix] = named[suffix]
        official["keyPressDescriptor"] = f"(JIL{named['keyEvent']};)V"
        official["hudRenderDescriptor"] = f"(L{named['graphics']};L{named['delta']};)V"
        official["titleRenderDescriptor"] = f"(L{named['graphics']};IIF)V"
        official["drawStringDescriptor"] = f"(L{named['font']};Ljava/lang/String;III)V"
        official["keyPressFormat"] = "event"
        official["hudRender"] = "extractRenderState"
        official["titleRender"] = "extractRenderState"
        official["worldCameraSlot"] = "4" if minecraft.startswith("26.1") or minecraft == "26.2" else named.get("worldCameraSlot", "3")
    else:
        mapping_path = ROOT / ".deps" / f"minecraft-{minecraft}-mappings.txt"
        classes, methods = read_mappings(mapping_path)
        for key in CLASS_KEYS:
            owner = named[key]
            if key == "keyEvent" and owner not in classes:
                named.pop(key)
                continue
            official[key] = classes[owner]

        def method(alias, owner_key, name, descriptor):
            owner = named[owner_key]
            mapped_name = methods.get((owner, name, descriptor))
            mapped_descriptor = descriptor
            if mapped_name is None and alias in ("packetSend", "packetReceive"):
                packet = "net/minecraft/network/protocol/Packet"
                candidates = []
                for (candidate_owner, candidate_name, candidate_descriptor), candidate_mapped in methods.items():
                    if candidate_owner != owner or candidate_name != name:
                        continue
                    if "L" + packet + ";" not in candidate_descriptor:
                        continue
                    mapped = map_descriptor(candidate_descriptor, classes)
                    if alias == "packetSend" and candidate_descriptor.count("L" + packet + ";") != 1:
                        continue
                    score = mapped.count("L")
                    if alias == "packetSend" and "Lio/netty/channel/ChannelFutureListener;" in mapped:
                        score += 20
                    candidates.append((score, candidate_mapped, mapped))
                if candidates:
                    _, mapped_name, mapped_descriptor = max(candidates)
            if mapped_name is None and alias == "drawString":
                prefix = "(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III"
                candidates = [(100 if descriptor.startswith(prefix + ")") else 0,
                              mapped, descriptor)
                             for (candidate_owner, candidate_name, descriptor), mapped in methods.items()
                             if candidate_owner == owner and candidate_name == name and descriptor.startswith(prefix)]
                if candidates:
                    _, mapped_name, mapped_descriptor = max(candidates)
            if mapped_name is None and alias in ("worldRender", "entitySubmit"):
                candidates = [(descriptor.count("L"), mapped, descriptor)
                              for (candidate_owner, candidate_name, descriptor), mapped in methods.items()
                              if candidate_owner == owner and candidate_name == name]
                if alias == "entitySubmit" and not candidates:
                    candidates = [(descriptor.count("L"), mapped, descriptor)
                                  for (candidate_owner, candidate_name, descriptor), mapped in methods.items()
                                  if candidate_owner == owner and candidate_name == "render"
                                  and "Lnet/minecraft/world/entity/Entity;" in descriptor
                                  and "Lcom/mojang/blaze3d/vertex/PoseStack;" in descriptor]
                if candidates:
                    _, mapped_name, mapped_descriptor = max(candidates)
            if mapped_name is None:
                raise ValueError(f"Minecraft {minecraft} mapping is missing {owner}.{name}{descriptor}")
            return mapped_name, map_descriptor(mapped_descriptor, classes)

        symbols = {
            "tick": ("client", named["tick"], "()V"),
            "frame": ("client", named["frame"], "(Z)V"),
            "packetSend": ("connection", named["packetSend"], named["packetSendDescriptor"]),
            "packetReceive": ("connection", named["packetReceive"], named["packetReceiveDescriptor"]),
            "worldRender": ("levelRenderer", named["worldRender"], named["worldRenderDescriptor"]),
            "entitySubmit": ("entityDispatcher", named["entitySubmit"], named["entitySubmitDescriptor"]),
        }
        key_event_descriptor = f"(JIL{named['keyEvent']};)V" if "keyEvent" in named else ""
        raw_key_descriptor = "(JIIII)V"
        keyboard_owner = named["keyboard"]
        if key_event_descriptor and (keyboard_owner, named["keyPress"], key_event_descriptor) in methods:
            key_descriptor = key_event_descriptor
            official["keyPressFormat"] = "event"
        elif (keyboard_owner, named["keyPress"], raw_key_descriptor) in methods:
            key_descriptor = raw_key_descriptor
            official["keyPressFormat"] = "raw"
        else:
            candidates = [descriptor for owner, name, descriptor in methods if owner == keyboard_owner and name == named["keyPress"]]
            raise ValueError(f"Minecraft {minecraft} has unsupported KeyboardHandler.keyPress descriptors: {candidates}")
        symbols["keyPress"] = ("keyboard", named["keyPress"], key_descriptor)
        symbols["hudRender"] = ("hud", named["render"], f"(L{named['graphics']};L{named['delta']};)V")
        symbols["titleRender"] = ("title", named["render"], f"(L{named['graphics']};IIF)V")
        symbols["drawString"] = ("graphics", named["drawString"], f"(L{named['font']};Ljava/lang/String;III)V")
        for key, (owner_key, name, descriptor) in symbols.items():
            mapped_name, mapped_descriptor = method(key, owner_key, name, descriptor)
            official[key] = mapped_name
            if key in ("packetSend", "packetReceive", "worldRender", "entitySubmit"):
                official[key + "Descriptor"] = mapped_descriptor
            elif key == "keyPress":
                official["keyPressDescriptor"] = mapped_descriptor
            elif key in ("hudRender", "titleRender"):
                official[key + "Descriptor"] = mapped_descriptor
            elif key == "drawString":
                official["drawStringDescriptor"] = mapped_descriptor
        official["render"] = official["hudRender"]
        camera = classes.get("net/minecraft/client/Camera", "net/minecraft/client/Camera")
        official["worldCameraSlot"] = str(camera_slot(official["worldRenderDescriptor"], camera))
        state_class = "net/minecraft/client/renderer/entity/state/EntityRenderState"
        if state_class not in classes or "L" + classes[state_class] + ";" not in official["entitySubmitDescriptor"]:
            official["entityRenderFormat"] = "legacy"
        else:
            official["entityRenderFormat"] = "state"

    all_values = {"runtimeNamespace": "official"}
    all_values.update({"named." + key: value for key, value in named.items()})
    all_values.update({"official." + key: value for key, value in official.items()})
    output = "".join(f"{key}={all_values[key]}\n" for key in sorted(all_values))
    Path(destination).parent.mkdir(parents=True, exist_ok=True)
    Path(destination).write_text(output, encoding="utf-8")
    return Path(destination)


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser()
    parser.add_argument("minecraft", choices=json.loads((ROOT / "tools/minecraft_versions.json").read_text()))
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    output = args.output or ROOT / f"build/targets/{args.minecraft}/adapter.properties"
    print(generate(args.minecraft, output))
