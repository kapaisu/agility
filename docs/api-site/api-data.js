const AGILITY_REFERENCE = [
  {
    "name": "AgilityMod",
    "qualified": "dev.agility.api.AgilityMod",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "interface",
    "declaration": "public interface AgilityMod",
    "description": "",
    "members": [
      {
        "id": "onInitialize(dev.agility.api.ModContext)",
        "name": "onInitialize",
        "signature": "void onInitialize(ModContext context) throws Exception",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/AgilityMod.java",
    "reference": "../../build/docs/api/dev/agility/api/AgilityMod.html"
  },
  {
    "name": "ArmorSlot",
    "qualified": "dev.agility.api.ArmorSlot",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "enum",
    "declaration": "public enum ArmorSlot extends Enum<ArmorSlot>",
    "description": "",
    "members": [
      {
        "id": "HEAD",
        "name": "HEAD",
        "signature": "public static final ArmorSlot HEAD",
        "description": ""
      },
      {
        "id": "CHEST",
        "name": "CHEST",
        "signature": "public static final ArmorSlot CHEST",
        "description": ""
      },
      {
        "id": "LEGS",
        "name": "LEGS",
        "signature": "public static final ArmorSlot LEGS",
        "description": ""
      },
      {
        "id": "FEET",
        "name": "FEET",
        "signature": "public static final ArmorSlot FEET",
        "description": ""
      },
      {
        "id": "values()",
        "name": "values",
        "signature": "public static ArmorSlot[] values()",
        "description": "Returns an array containing the constants of this enum class, in the order they are declared."
      },
      {
        "id": "valueOf(java.lang.String)",
        "name": "valueOf",
        "signature": "public static ArmorSlot valueOf(String name)",
        "description": "Returns the enum constant of this class with the specified name. The string must match exactly an identifier used to declare an enum constant in this class. (Extraneous whitespace characters are not permitted.)"
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ArmorSlot.java",
    "reference": "../../build/docs/api/dev/agility/api/ArmorSlot.html"
  },
  {
    "name": "ClientAccess",
    "qualified": "dev.agility.api.ClientAccess",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "interface",
    "declaration": "public interface ClientAccess",
    "description": "",
    "members": [
      {
        "id": "fps()",
        "name": "fps",
        "signature": "int fps()",
        "description": ""
      },
      {
        "id": "inWorld()",
        "name": "inWorld",
        "signature": "boolean inWorld()",
        "description": ""
      },
      {
        "id": "screenOpen()",
        "name": "screenOpen",
        "signature": "boolean screenOpen()",
        "description": ""
      },
      {
        "id": "isCurrentScreen(dev.agility.api.ui.ClientScreen)",
        "name": "isCurrentScreen",
        "signature": "boolean isCurrentScreen(ClientScreen screen)",
        "description": ""
      },
      {
        "id": "keyDown(int)",
        "name": "keyDown",
        "signature": "boolean keyDown(int key)",
        "description": ""
      },
      {
        "id": "mouseDown(int)",
        "name": "mouseDown",
        "signature": "boolean mouseDown(int button)",
        "description": ""
      },
      {
        "id": "openScreen(dev.agility.api.ui.ClientScreen)",
        "name": "openScreen",
        "signature": "void openScreen(ClientScreen screen)",
        "description": ""
      },
      {
        "id": "closeScreen()",
        "name": "closeScreen",
        "signature": "void closeScreen()",
        "description": ""
      },
      {
        "id": "player()",
        "name": "player",
        "signature": "default PlayerSnapshot player()",
        "description": ""
      },
      {
        "id": "armor(dev.agility.api.ArmorSlot)",
        "name": "armor",
        "signature": "default ItemView armor(ArmorSlot slot)",
        "description": ""
      },
      {
        "id": "status()",
        "name": "status",
        "signature": "default PlayerStatus status()",
        "description": ""
      },
      {
        "id": "world()",
        "name": "world",
        "signature": "default WorldInfo world()",
        "description": ""
      },
      {
        "id": "gameDirectory()",
        "name": "gameDirectory",
        "signature": "default Path gameDirectory()",
        "description": ""
      },
      {
        "id": "chat(java.lang.String)",
        "name": "chat",
        "signature": "default void chat(String message)",
        "description": ""
      },
      {
        "id": "sendChat(java.lang.String)",
        "name": "sendChat",
        "signature": "default void sendChat(String message)",
        "description": ""
      },
      {
        "id": "sendCommand(java.lang.String)",
        "name": "sendCommand",
        "signature": "default void sendCommand(String command)",
        "description": ""
      },
      {
        "id": "clipboard()",
        "name": "clipboard",
        "signature": "default String clipboard()",
        "description": ""
      },
      {
        "id": "setClipboard(java.lang.String)",
        "name": "setClipboard",
        "signature": "default void setClipboard(String text)",
        "description": ""
      },
      {
        "id": "playSound(java.lang.String,float,float)",
        "name": "playSound",
        "signature": "default void playSound(String id, float volume, float pitch)",
        "description": ""
      },
      {
        "id": "pickImage()",
        "name": "pickImage",
        "signature": "default CompletableFuture<Optional<Path>> pickImage()",
        "description": ""
      },
      {
        "id": "readImage(java.nio.file.Path)",
        "name": "readImage",
        "signature": "default Bitmap readImage(Path file) throws IOException",
        "description": ""
      },
      {
        "id": "readImage(byte[])",
        "name": "readImage",
        "signature": "default Bitmap readImage(byte[] data) throws IOException",
        "description": ""
      },
      {
        "id": "picture(dev.agility.api.ui.Bitmap)",
        "name": "picture",
        "signature": "default Picture picture(Bitmap bitmap)",
        "description": ""
      },
      {
        "id": "font(float)",
        "name": "font",
        "signature": "default Font font(float size)",
        "description": ""
      },
      {
        "id": "font(dev.agility.api.ui.Font.Weight,float)",
        "name": "font",
        "signature": "default Font font(Font.Weight weight, float size)",
        "description": ""
      },
      {
        "id": "font(byte[],float)",
        "name": "font",
        "signature": "default Font font(byte[] trueType, float size)",
        "description": ""
      },
      {
        "id": "mouseX()",
        "name": "mouseX",
        "signature": "default double mouseX()",
        "description": ""
      },
      {
        "id": "mouseY()",
        "name": "mouseY",
        "signature": "default double mouseY()",
        "description": ""
      },
      {
        "id": "setCape(dev.agility.api.ui.Bitmap)",
        "name": "setCape",
        "signature": "default void setCape(Bitmap cape)",
        "description": ""
      },
      {
        "id": "clearCape()",
        "name": "clearCape",
        "signature": "default void clearCape()",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ClientAccess.java",
    "reference": "../../build/docs/api/dev/agility/api/ClientAccess.html"
  },
  {
    "name": "CommandCallback",
    "qualified": "dev.agility.api.CommandCallback",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface CommandCallback",
    "description": "",
    "members": [
      {
        "id": "run(dev.agility.api.CommandSource,java.lang.String)",
        "name": "run",
        "signature": "void run(CommandSource source, String arguments) throws Exception",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/CommandCallback.java",
    "reference": "../../build/docs/api/dev/agility/api/CommandCallback.html"
  },
  {
    "name": "CommandSource",
    "qualified": "dev.agility.api.CommandSource",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "interface",
    "declaration": "public interface CommandSource",
    "description": "",
    "members": [
      {
        "id": "name()",
        "name": "name",
        "signature": "String name()",
        "description": ""
      },
      {
        "id": "player()",
        "name": "player",
        "signature": "Optional<UUID> player()",
        "description": ""
      },
      {
        "id": "hasPermission(int)",
        "name": "hasPermission",
        "signature": "boolean hasPermission(int level)",
        "description": ""
      },
      {
        "id": "reply(java.lang.String)",
        "name": "reply",
        "signature": "void reply(String message)",
        "description": ""
      },
      {
        "id": "fail(java.lang.String)",
        "name": "fail",
        "signature": "void fail(String message)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/CommandSource.java",
    "reference": "../../build/docs/api/dev/agility/api/CommandSource.html"
  },
  {
    "name": "Config",
    "qualified": "dev.agility.api.Config",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "class",
    "declaration": "public final class Config extends Object",
    "description": "",
    "members": [
      {
        "id": "open(java.nio.file.Path)",
        "name": "open",
        "signature": "public static Config open(Path file)",
        "description": ""
      },
      {
        "id": "file()",
        "name": "file",
        "signature": "public Path file()",
        "description": ""
      },
      {
        "id": "keys()",
        "name": "keys",
        "signature": "public Set<String> keys()",
        "description": ""
      },
      {
        "id": "has(java.lang.String)",
        "name": "has",
        "signature": "public boolean has(String key)",
        "description": ""
      },
      {
        "id": "string(java.lang.String,java.lang.String)",
        "name": "string",
        "signature": "public String string(String key, String fallback)",
        "description": ""
      },
      {
        "id": "flag(java.lang.String,boolean)",
        "name": "flag",
        "signature": "public boolean flag(String key, boolean fallback)",
        "description": ""
      },
      {
        "id": "integer(java.lang.String,int)",
        "name": "integer",
        "signature": "public int integer(String key, int fallback)",
        "description": ""
      },
      {
        "id": "integer(java.lang.String,int,int,int)",
        "name": "integer",
        "signature": "public int integer(String key, int fallback, int min, int max)",
        "description": ""
      },
      {
        "id": "number(java.lang.String,double)",
        "name": "number",
        "signature": "public double number(String key, double fallback)",
        "description": ""
      },
      {
        "id": "set(java.lang.String,java.lang.String)",
        "name": "set",
        "signature": "public Config set(String key, String value)",
        "description": ""
      },
      {
        "id": "set(java.lang.String,boolean)",
        "name": "set",
        "signature": "public Config set(String key, boolean value)",
        "description": ""
      },
      {
        "id": "set(java.lang.String,int)",
        "name": "set",
        "signature": "public Config set(String key, int value)",
        "description": ""
      },
      {
        "id": "set(java.lang.String,double)",
        "name": "set",
        "signature": "public Config set(String key, double value)",
        "description": ""
      },
      {
        "id": "remove(java.lang.String)",
        "name": "remove",
        "signature": "public Config remove(String key)",
        "description": ""
      },
      {
        "id": "dirty()",
        "name": "dirty",
        "signature": "public boolean dirty()",
        "description": ""
      },
      {
        "id": "save()",
        "name": "save",
        "signature": "public void save() throws IOException",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/Config.java",
    "reference": "../../build/docs/api/dev/agility/api/Config.html"
  },
  {
    "name": "Environment",
    "qualified": "dev.agility.api.Environment",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "enum",
    "declaration": "public enum Environment extends Enum<Environment>",
    "description": "",
    "members": [
      {
        "id": "CLIENT",
        "name": "CLIENT",
        "signature": "public static final Environment CLIENT",
        "description": ""
      },
      {
        "id": "SERVER",
        "name": "SERVER",
        "signature": "public static final Environment SERVER",
        "description": ""
      },
      {
        "id": "values()",
        "name": "values",
        "signature": "public static Environment[] values()",
        "description": "Returns an array containing the constants of this enum class, in the order they are declared."
      },
      {
        "id": "valueOf(java.lang.String)",
        "name": "valueOf",
        "signature": "public static Environment valueOf(String name)",
        "description": "Returns the enum constant of this class with the specified name. The string must match exactly an identifier used to declare an enum constant in this class. (Extraneous whitespace characters are not permitted.)"
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/Environment.java",
    "reference": "../../build/docs/api/dev/agility/api/Environment.html"
  },
  {
    "name": "ItemView",
    "qualified": "dev.agility.api.ItemView",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "record",
    "declaration": "public record ItemView(String id, String name, int count, int damage, int maxDamage) extends Record",
    "description": "",
    "members": [
      {
        "id": "EMPTY",
        "name": "EMPTY",
        "signature": "public static final ItemView EMPTY",
        "description": ""
      },
      {
        "id": "<init>(java.lang.String,java.lang.String,int,int,int)",
        "name": "ItemView",
        "signature": "public ItemView(String id, String name, int count, int damage, int maxDamage)",
        "description": "Creates an instance of a ItemView record class."
      },
      {
        "id": "empty()",
        "name": "empty",
        "signature": "public boolean empty()",
        "description": ""
      },
      {
        "id": "remaining()",
        "name": "remaining",
        "signature": "public int remaining()",
        "description": ""
      },
      {
        "id": "durabilityPercent()",
        "name": "durabilityPercent",
        "signature": "public int durabilityPercent()",
        "description": ""
      },
      {
        "id": "toString()",
        "name": "toString",
        "signature": "public final String toString()",
        "description": "Returns a string representation of this record class. The representation contains the name of the class, followed by the name and value of each of the record components."
      },
      {
        "id": "hashCode()",
        "name": "hashCode",
        "signature": "public final int hashCode()",
        "description": "Returns a hash code value for this object. The value is derived from the hash code of each of the record components."
      },
      {
        "id": "equals(java.lang.Object)",
        "name": "equals",
        "signature": "public final boolean equals(Object o)",
        "description": "Indicates whether some other object is \"equal to\" this one. The objects are equal if the other object is of the same class and if all the record components are equal. Reference components are compared with Objects::equals(Object,Object); primitive components are compared with the compare method from their corresponding wrapper classes."
      },
      {
        "id": "id()",
        "name": "id",
        "signature": "public String id()",
        "description": "Returns the value of the id record component."
      },
      {
        "id": "name()",
        "name": "name",
        "signature": "public String name()",
        "description": "Returns the value of the name record component."
      },
      {
        "id": "count()",
        "name": "count",
        "signature": "public int count()",
        "description": "Returns the value of the count record component."
      },
      {
        "id": "damage()",
        "name": "damage",
        "signature": "public int damage()",
        "description": "Returns the value of the damage record component."
      },
      {
        "id": "maxDamage()",
        "name": "maxDamage",
        "signature": "public int maxDamage()",
        "description": "Returns the value of the maxDamage record component."
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ItemView.java",
    "reference": "../../build/docs/api/dev/agility/api/ItemView.html"
  },
  {
    "name": "KeyCallback",
    "qualified": "dev.agility.api.KeyCallback",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface KeyCallback",
    "description": "",
    "members": [
      {
        "id": "onKey(int,int,int,int)",
        "name": "onKey",
        "signature": "boolean onKey(int key, int scancode, int action, int modifiers) throws Exception",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/KeyCallback.java",
    "reference": "../../build/docs/api/dev/agility/api/KeyCallback.html"
  },
  {
    "name": "Keys",
    "qualified": "dev.agility.api.Keys",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "class",
    "declaration": "public final class Keys extends Object",
    "description": "",
    "members": [
      {
        "id": "RELEASE",
        "name": "RELEASE",
        "signature": "public static final int RELEASE",
        "description": ""
      },
      {
        "id": "PRESS",
        "name": "PRESS",
        "signature": "public static final int PRESS",
        "description": ""
      },
      {
        "id": "REPEAT",
        "name": "REPEAT",
        "signature": "public static final int REPEAT",
        "description": ""
      },
      {
        "id": "SPACE",
        "name": "SPACE",
        "signature": "public static final int SPACE",
        "description": ""
      },
      {
        "id": "A",
        "name": "A",
        "signature": "public static final int A",
        "description": ""
      },
      {
        "id": "D",
        "name": "D",
        "signature": "public static final int D",
        "description": ""
      },
      {
        "id": "S",
        "name": "S",
        "signature": "public static final int S",
        "description": ""
      },
      {
        "id": "W",
        "name": "W",
        "signature": "public static final int W",
        "description": ""
      },
      {
        "id": "ESCAPE",
        "name": "ESCAPE",
        "signature": "public static final int ESCAPE",
        "description": ""
      },
      {
        "id": "ENTER",
        "name": "ENTER",
        "signature": "public static final int ENTER",
        "description": ""
      },
      {
        "id": "TAB",
        "name": "TAB",
        "signature": "public static final int TAB",
        "description": ""
      },
      {
        "id": "RIGHT",
        "name": "RIGHT",
        "signature": "public static final int RIGHT",
        "description": ""
      },
      {
        "id": "LEFT",
        "name": "LEFT",
        "signature": "public static final int LEFT",
        "description": ""
      },
      {
        "id": "DOWN",
        "name": "DOWN",
        "signature": "public static final int DOWN",
        "description": ""
      },
      {
        "id": "UP",
        "name": "UP",
        "signature": "public static final int UP",
        "description": ""
      },
      {
        "id": "RIGHT_SHIFT",
        "name": "RIGHT_SHIFT",
        "signature": "public static final int RIGHT_SHIFT",
        "description": ""
      },
      {
        "id": "B",
        "name": "B",
        "signature": "public static final int B",
        "description": ""
      },
      {
        "id": "C",
        "name": "C",
        "signature": "public static final int C",
        "description": ""
      },
      {
        "id": "E",
        "name": "E",
        "signature": "public static final int E",
        "description": ""
      },
      {
        "id": "F",
        "name": "F",
        "signature": "public static final int F",
        "description": ""
      },
      {
        "id": "G",
        "name": "G",
        "signature": "public static final int G",
        "description": ""
      },
      {
        "id": "H",
        "name": "H",
        "signature": "public static final int H",
        "description": ""
      },
      {
        "id": "I",
        "name": "I",
        "signature": "public static final int I",
        "description": ""
      },
      {
        "id": "J",
        "name": "J",
        "signature": "public static final int J",
        "description": ""
      },
      {
        "id": "K",
        "name": "K",
        "signature": "public static final int K",
        "description": ""
      },
      {
        "id": "L",
        "name": "L",
        "signature": "public static final int L",
        "description": ""
      },
      {
        "id": "M",
        "name": "M",
        "signature": "public static final int M",
        "description": ""
      },
      {
        "id": "N",
        "name": "N",
        "signature": "public static final int N",
        "description": ""
      },
      {
        "id": "O",
        "name": "O",
        "signature": "public static final int O",
        "description": ""
      },
      {
        "id": "P",
        "name": "P",
        "signature": "public static final int P",
        "description": ""
      },
      {
        "id": "Q",
        "name": "Q",
        "signature": "public static final int Q",
        "description": ""
      },
      {
        "id": "R",
        "name": "R",
        "signature": "public static final int R",
        "description": ""
      },
      {
        "id": "T",
        "name": "T",
        "signature": "public static final int T",
        "description": ""
      },
      {
        "id": "U",
        "name": "U",
        "signature": "public static final int U",
        "description": ""
      },
      {
        "id": "V",
        "name": "V",
        "signature": "public static final int V",
        "description": ""
      },
      {
        "id": "X",
        "name": "X",
        "signature": "public static final int X",
        "description": ""
      },
      {
        "id": "Y",
        "name": "Y",
        "signature": "public static final int Y",
        "description": ""
      },
      {
        "id": "Z",
        "name": "Z",
        "signature": "public static final int Z",
        "description": ""
      },
      {
        "id": "DIGIT_0",
        "name": "DIGIT_0",
        "signature": "public static final int DIGIT_0",
        "description": ""
      },
      {
        "id": "DIGIT_1",
        "name": "DIGIT_1",
        "signature": "public static final int DIGIT_1",
        "description": ""
      },
      {
        "id": "DIGIT_2",
        "name": "DIGIT_2",
        "signature": "public static final int DIGIT_2",
        "description": ""
      },
      {
        "id": "DIGIT_3",
        "name": "DIGIT_3",
        "signature": "public static final int DIGIT_3",
        "description": ""
      },
      {
        "id": "DIGIT_4",
        "name": "DIGIT_4",
        "signature": "public static final int DIGIT_4",
        "description": ""
      },
      {
        "id": "DIGIT_5",
        "name": "DIGIT_5",
        "signature": "public static final int DIGIT_5",
        "description": ""
      },
      {
        "id": "DIGIT_6",
        "name": "DIGIT_6",
        "signature": "public static final int DIGIT_6",
        "description": ""
      },
      {
        "id": "DIGIT_7",
        "name": "DIGIT_7",
        "signature": "public static final int DIGIT_7",
        "description": ""
      },
      {
        "id": "DIGIT_8",
        "name": "DIGIT_8",
        "signature": "public static final int DIGIT_8",
        "description": ""
      },
      {
        "id": "DIGIT_9",
        "name": "DIGIT_9",
        "signature": "public static final int DIGIT_9",
        "description": ""
      },
      {
        "id": "F1",
        "name": "F1",
        "signature": "public static final int F1",
        "description": ""
      },
      {
        "id": "F2",
        "name": "F2",
        "signature": "public static final int F2",
        "description": ""
      },
      {
        "id": "F3",
        "name": "F3",
        "signature": "public static final int F3",
        "description": ""
      },
      {
        "id": "F4",
        "name": "F4",
        "signature": "public static final int F4",
        "description": ""
      },
      {
        "id": "F5",
        "name": "F5",
        "signature": "public static final int F5",
        "description": ""
      },
      {
        "id": "F6",
        "name": "F6",
        "signature": "public static final int F6",
        "description": ""
      },
      {
        "id": "F7",
        "name": "F7",
        "signature": "public static final int F7",
        "description": ""
      },
      {
        "id": "F8",
        "name": "F8",
        "signature": "public static final int F8",
        "description": ""
      },
      {
        "id": "F9",
        "name": "F9",
        "signature": "public static final int F9",
        "description": ""
      },
      {
        "id": "F10",
        "name": "F10",
        "signature": "public static final int F10",
        "description": ""
      },
      {
        "id": "F11",
        "name": "F11",
        "signature": "public static final int F11",
        "description": ""
      },
      {
        "id": "F12",
        "name": "F12",
        "signature": "public static final int F12",
        "description": ""
      },
      {
        "id": "BACKSPACE",
        "name": "BACKSPACE",
        "signature": "public static final int BACKSPACE",
        "description": ""
      },
      {
        "id": "INSERT",
        "name": "INSERT",
        "signature": "public static final int INSERT",
        "description": ""
      },
      {
        "id": "DELETE",
        "name": "DELETE",
        "signature": "public static final int DELETE",
        "description": ""
      },
      {
        "id": "PAGE_UP",
        "name": "PAGE_UP",
        "signature": "public static final int PAGE_UP",
        "description": ""
      },
      {
        "id": "PAGE_DOWN",
        "name": "PAGE_DOWN",
        "signature": "public static final int PAGE_DOWN",
        "description": ""
      },
      {
        "id": "HOME",
        "name": "HOME",
        "signature": "public static final int HOME",
        "description": ""
      },
      {
        "id": "END",
        "name": "END",
        "signature": "public static final int END",
        "description": ""
      },
      {
        "id": "MINUS",
        "name": "MINUS",
        "signature": "public static final int MINUS",
        "description": ""
      },
      {
        "id": "EQUAL",
        "name": "EQUAL",
        "signature": "public static final int EQUAL",
        "description": ""
      },
      {
        "id": "LEFT_SHIFT",
        "name": "LEFT_SHIFT",
        "signature": "public static final int LEFT_SHIFT",
        "description": ""
      },
      {
        "id": "LEFT_CONTROL",
        "name": "LEFT_CONTROL",
        "signature": "public static final int LEFT_CONTROL",
        "description": ""
      },
      {
        "id": "LEFT_ALT",
        "name": "LEFT_ALT",
        "signature": "public static final int LEFT_ALT",
        "description": ""
      },
      {
        "id": "RIGHT_CONTROL",
        "name": "RIGHT_CONTROL",
        "signature": "public static final int RIGHT_CONTROL",
        "description": ""
      },
      {
        "id": "RIGHT_ALT",
        "name": "RIGHT_ALT",
        "signature": "public static final int RIGHT_ALT",
        "description": ""
      },
      {
        "id": "MOD_SHIFT",
        "name": "MOD_SHIFT",
        "signature": "public static final int MOD_SHIFT",
        "description": ""
      },
      {
        "id": "MOD_CONTROL",
        "name": "MOD_CONTROL",
        "signature": "public static final int MOD_CONTROL",
        "description": ""
      },
      {
        "id": "MOD_ALT",
        "name": "MOD_ALT",
        "signature": "public static final int MOD_ALT",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/Keys.java",
    "reference": "../../build/docs/api/dev/agility/api/Keys.html"
  },
  {
    "name": "ModContext",
    "qualified": "dev.agility.api.ModContext",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "interface",
    "declaration": "public interface ModContext",
    "description": "",
    "members": [
      {
        "id": "modId()",
        "name": "modId",
        "signature": "String modId()",
        "description": ""
      },
      {
        "id": "environment()",
        "name": "environment",
        "signature": "default Environment environment()",
        "description": ""
      },
      {
        "id": "everyTicks(java.lang.String,int,dev.agility.api.TickCallback)",
        "name": "everyTicks",
        "signature": "Subscription everyTicks(String name, int intervalTicks, TickCallback callback)",
        "description": ""
      },
      {
        "id": "afterFrame(java.lang.String,java.lang.Runnable)",
        "name": "afterFrame",
        "signature": "Subscription afterFrame(String name, Runnable callback)",
        "description": ""
      },
      {
        "id": "onHud(java.lang.String,dev.agility.api.ui.HudCallback)",
        "name": "onHud",
        "signature": "Subscription onHud(String name, HudCallback callback)",
        "description": ""
      },
      {
        "id": "onKey(java.lang.String,dev.agility.api.KeyCallback)",
        "name": "onKey",
        "signature": "Subscription onKey(String name, KeyCallback callback)",
        "description": ""
      },
      {
        "id": "client()",
        "name": "client",
        "signature": "ClientAccess client()",
        "description": ""
      },
      {
        "id": "clientScheduler()",
        "name": "clientScheduler",
        "signature": "default ClientScheduler clientScheduler()",
        "description": ""
      },
      {
        "id": "configDirectory()",
        "name": "configDirectory",
        "signature": "Path configDirectory()",
        "description": ""
      },
      {
        "id": "config()",
        "name": "config",
        "signature": "default Config config()",
        "description": ""
      },
      {
        "id": "mods()",
        "name": "mods",
        "signature": "default List<ModInfo> mods()",
        "description": ""
      },
      {
        "id": "onWorldChange(java.lang.String,dev.agility.api.WorldCallback)",
        "name": "onWorldChange",
        "signature": "default Subscription onWorldChange(String name, WorldCallback callback)",
        "description": ""
      },
      {
        "id": "onPacket(java.lang.String,dev.agility.api.event.PacketCallback)",
        "name": "onPacket",
        "signature": "default Subscription onPacket(String name, PacketCallback callback)",
        "description": ""
      },
      {
        "id": "onWorldRender(java.lang.String,dev.agility.api.event.EventCallback)",
        "name": "onWorldRender",
        "signature": "default Subscription onWorldRender(String name, EventCallback<WorldRenderEvent> callback)",
        "description": ""
      },
      {
        "id": "onEntityRender(java.lang.String,dev.agility.api.event.EventCallback)",
        "name": "onEntityRender",
        "signature": "default Subscription onEntityRender(String name, EventCallback<EntityRenderEvent> callback)",
        "description": ""
      },
      {
        "id": "server()",
        "name": "server",
        "signature": "default ServerAccess server()",
        "description": ""
      },
      {
        "id": "serverScheduler()",
        "name": "serverScheduler",
        "signature": "default ServerScheduler serverScheduler()",
        "description": ""
      },
      {
        "id": "onPlayerJoin(java.lang.String,dev.agility.api.PlayerCallback)",
        "name": "onPlayerJoin",
        "signature": "default Subscription onPlayerJoin(String name, PlayerCallback callback)",
        "description": ""
      },
      {
        "id": "onPlayerLeave(java.lang.String,dev.agility.api.PlayerCallback)",
        "name": "onPlayerLeave",
        "signature": "default Subscription onPlayerLeave(String name, PlayerCallback callback)",
        "description": ""
      },
      {
        "id": "onServerStopping(java.lang.String,java.lang.Runnable)",
        "name": "onServerStopping",
        "signature": "default Subscription onServerStopping(String name, Runnable callback)",
        "description": ""
      },
      {
        "id": "registerCommand(java.lang.String,int,dev.agility.api.CommandCallback)",
        "name": "registerCommand",
        "signature": "default Subscription registerCommand(String name, int permissionLevel, CommandCallback callback)",
        "description": ""
      },
      {
        "id": "registerCommand(java.lang.String,dev.agility.api.CommandCallback)",
        "name": "registerCommand",
        "signature": "default Subscription registerCommand(String name, CommandCallback callback)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ModContext.java",
    "reference": "../../build/docs/api/dev/agility/api/ModContext.html"
  },
  {
    "name": "ModInfo",
    "qualified": "dev.agility.api.ModInfo",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "record",
    "declaration": "public record ModInfo(String id, String version) extends Record",
    "description": "",
    "members": [
      {
        "id": "<init>(java.lang.String,java.lang.String)",
        "name": "ModInfo",
        "signature": "public ModInfo(String id, String version)",
        "description": "Creates an instance of a ModInfo record class."
      },
      {
        "id": "toString()",
        "name": "toString",
        "signature": "public final String toString()",
        "description": "Returns a string representation of this record class. The representation contains the name of the class, followed by the name and value of each of the record components."
      },
      {
        "id": "hashCode()",
        "name": "hashCode",
        "signature": "public final int hashCode()",
        "description": "Returns a hash code value for this object. The value is derived from the hash code of each of the record components."
      },
      {
        "id": "equals(java.lang.Object)",
        "name": "equals",
        "signature": "public final boolean equals(Object o)",
        "description": "Indicates whether some other object is \"equal to\" this one. The objects are equal if the other object is of the same class and if all the record components are equal. All components in this record class are compared with Objects::equals(Object,Object)."
      },
      {
        "id": "id()",
        "name": "id",
        "signature": "public String id()",
        "description": "Returns the value of the id record component."
      },
      {
        "id": "version()",
        "name": "version",
        "signature": "public String version()",
        "description": "Returns the value of the version record component."
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ModInfo.java",
    "reference": "../../build/docs/api/dev/agility/api/ModInfo.html"
  },
  {
    "name": "PlayerCallback",
    "qualified": "dev.agility.api.PlayerCallback",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface PlayerCallback",
    "description": "",
    "members": [
      {
        "id": "onPlayer(dev.agility.api.PlayerView)",
        "name": "onPlayer",
        "signature": "void onPlayer(PlayerView player) throws Exception",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/PlayerCallback.java",
    "reference": "../../build/docs/api/dev/agility/api/PlayerCallback.html"
  },
  {
    "name": "PlayerSnapshot",
    "qualified": "dev.agility.api.PlayerSnapshot",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "record",
    "declaration": "public record PlayerSnapshot(boolean available, double x, double y, double z, double horizontalSpeed, int latencyMillis, boolean sprinting) extends Record",
    "description": "",
    "members": [
      {
        "id": "EMPTY",
        "name": "EMPTY",
        "signature": "public static final PlayerSnapshot EMPTY",
        "description": ""
      },
      {
        "id": "<init>(boolean,double,double,double,double,int,boolean)",
        "name": "PlayerSnapshot",
        "signature": "public PlayerSnapshot(boolean available, double x, double y, double z, double horizontalSpeed, int latencyMillis, boolean sprinting)",
        "description": "Creates an instance of a PlayerSnapshot record class."
      },
      {
        "id": "toString()",
        "name": "toString",
        "signature": "public final String toString()",
        "description": "Returns a string representation of this record class. The representation contains the name of the class, followed by the name and value of each of the record components."
      },
      {
        "id": "hashCode()",
        "name": "hashCode",
        "signature": "public final int hashCode()",
        "description": "Returns a hash code value for this object. The value is derived from the hash code of each of the record components."
      },
      {
        "id": "equals(java.lang.Object)",
        "name": "equals",
        "signature": "public final boolean equals(Object o)",
        "description": "Indicates whether some other object is \"equal to\" this one. The objects are equal if the other object is of the same class and if all the record components are equal. All components in this record class are compared with the compare method from their corresponding wrapper classes."
      },
      {
        "id": "available()",
        "name": "available",
        "signature": "public boolean available()",
        "description": "Returns the value of the available record component."
      },
      {
        "id": "x()",
        "name": "x",
        "signature": "public double x()",
        "description": "Returns the value of the x record component."
      },
      {
        "id": "y()",
        "name": "y",
        "signature": "public double y()",
        "description": "Returns the value of the y record component."
      },
      {
        "id": "z()",
        "name": "z",
        "signature": "public double z()",
        "description": "Returns the value of the z record component."
      },
      {
        "id": "horizontalSpeed()",
        "name": "horizontalSpeed",
        "signature": "public double horizontalSpeed()",
        "description": "Returns the value of the horizontalSpeed record component."
      },
      {
        "id": "latencyMillis()",
        "name": "latencyMillis",
        "signature": "public int latencyMillis()",
        "description": "Returns the value of the latencyMillis record component."
      },
      {
        "id": "sprinting()",
        "name": "sprinting",
        "signature": "public boolean sprinting()",
        "description": "Returns the value of the sprinting record component."
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/PlayerSnapshot.java",
    "reference": "../../build/docs/api/dev/agility/api/PlayerSnapshot.html"
  },
  {
    "name": "PlayerStatus",
    "qualified": "dev.agility.api.PlayerStatus",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "record",
    "declaration": "public record PlayerStatus(boolean available, String name, String uuid, float health, float maxHealth, int food, int experienceLevel, float yaw, float pitch, boolean onGround, String gameMode) extends Record",
    "description": "",
    "members": [
      {
        "id": "EMPTY",
        "name": "EMPTY",
        "signature": "public static final PlayerStatus EMPTY",
        "description": ""
      },
      {
        "id": "<init>(boolean,java.lang.String,java.lang.String,float,float,int,int,float,float,boolean,java.lang.String)",
        "name": "PlayerStatus",
        "signature": "public PlayerStatus(boolean available, String name, String uuid, float health, float maxHealth, int food, int experienceLevel, float yaw, float pitch, boolean onGround, String gameMode)",
        "description": "Creates an instance of a PlayerStatus record class."
      },
      {
        "id": "toString()",
        "name": "toString",
        "signature": "public final String toString()",
        "description": "Returns a string representation of this record class. The representation contains the name of the class, followed by the name and value of each of the record components."
      },
      {
        "id": "hashCode()",
        "name": "hashCode",
        "signature": "public final int hashCode()",
        "description": "Returns a hash code value for this object. The value is derived from the hash code of each of the record components."
      },
      {
        "id": "equals(java.lang.Object)",
        "name": "equals",
        "signature": "public final boolean equals(Object o)",
        "description": "Indicates whether some other object is \"equal to\" this one. The objects are equal if the other object is of the same class and if all the record components are equal. Reference components are compared with Objects::equals(Object,Object); primitive components are compared with the compare method from their corresponding wrapper classes."
      },
      {
        "id": "available()",
        "name": "available",
        "signature": "public boolean available()",
        "description": "Returns the value of the available record component."
      },
      {
        "id": "name()",
        "name": "name",
        "signature": "public String name()",
        "description": "Returns the value of the name record component."
      },
      {
        "id": "uuid()",
        "name": "uuid",
        "signature": "public String uuid()",
        "description": "Returns the value of the uuid record component."
      },
      {
        "id": "health()",
        "name": "health",
        "signature": "public float health()",
        "description": "Returns the value of the health record component."
      },
      {
        "id": "maxHealth()",
        "name": "maxHealth",
        "signature": "public float maxHealth()",
        "description": "Returns the value of the maxHealth record component."
      },
      {
        "id": "food()",
        "name": "food",
        "signature": "public int food()",
        "description": "Returns the value of the food record component."
      },
      {
        "id": "experienceLevel()",
        "name": "experienceLevel",
        "signature": "public int experienceLevel()",
        "description": "Returns the value of the experienceLevel record component."
      },
      {
        "id": "yaw()",
        "name": "yaw",
        "signature": "public float yaw()",
        "description": "Returns the value of the yaw record component."
      },
      {
        "id": "pitch()",
        "name": "pitch",
        "signature": "public float pitch()",
        "description": "Returns the value of the pitch record component."
      },
      {
        "id": "onGround()",
        "name": "onGround",
        "signature": "public boolean onGround()",
        "description": "Returns the value of the onGround record component."
      },
      {
        "id": "gameMode()",
        "name": "gameMode",
        "signature": "public String gameMode()",
        "description": "Returns the value of the gameMode record component."
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/PlayerStatus.java",
    "reference": "../../build/docs/api/dev/agility/api/PlayerStatus.html"
  },
  {
    "name": "PlayerView",
    "qualified": "dev.agility.api.PlayerView",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "record",
    "declaration": "public record PlayerView(UUID id, String name, String dimension, double x, double y, double z, int latencyMillis) extends Record",
    "description": "",
    "members": [
      {
        "id": "<init>(java.util.UUID,java.lang.String,java.lang.String,double,double,double,int)",
        "name": "PlayerView",
        "signature": "public PlayerView(UUID id, String name, String dimension, double x, double y, double z, int latencyMillis)",
        "description": "Creates an instance of a PlayerView record class."
      },
      {
        "id": "toString()",
        "name": "toString",
        "signature": "public final String toString()",
        "description": "Returns a string representation of this record class. The representation contains the name of the class, followed by the name and value of each of the record components."
      },
      {
        "id": "hashCode()",
        "name": "hashCode",
        "signature": "public final int hashCode()",
        "description": "Returns a hash code value for this object. The value is derived from the hash code of each of the record components."
      },
      {
        "id": "equals(java.lang.Object)",
        "name": "equals",
        "signature": "public final boolean equals(Object o)",
        "description": "Indicates whether some other object is \"equal to\" this one. The objects are equal if the other object is of the same class and if all the record components are equal. Reference components are compared with Objects::equals(Object,Object); primitive components are compared with the compare method from their corresponding wrapper classes."
      },
      {
        "id": "id()",
        "name": "id",
        "signature": "public UUID id()",
        "description": "Returns the value of the id record component."
      },
      {
        "id": "name()",
        "name": "name",
        "signature": "public String name()",
        "description": "Returns the value of the name record component."
      },
      {
        "id": "dimension()",
        "name": "dimension",
        "signature": "public String dimension()",
        "description": "Returns the value of the dimension record component."
      },
      {
        "id": "x()",
        "name": "x",
        "signature": "public double x()",
        "description": "Returns the value of the x record component."
      },
      {
        "id": "y()",
        "name": "y",
        "signature": "public double y()",
        "description": "Returns the value of the y record component."
      },
      {
        "id": "z()",
        "name": "z",
        "signature": "public double z()",
        "description": "Returns the value of the z record component."
      },
      {
        "id": "latencyMillis()",
        "name": "latencyMillis",
        "signature": "public int latencyMillis()",
        "description": "Returns the value of the latencyMillis record component."
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/PlayerView.java",
    "reference": "../../build/docs/api/dev/agility/api/PlayerView.html"
  },
  {
    "name": "ServerAccess",
    "qualified": "dev.agility.api.ServerAccess",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "interface",
    "declaration": "public interface ServerAccess",
    "description": "",
    "members": [
      {
        "id": "tickCount()",
        "name": "tickCount",
        "signature": "long tickCount()",
        "description": ""
      },
      {
        "id": "averageTickMillis()",
        "name": "averageTickMillis",
        "signature": "double averageTickMillis()",
        "description": ""
      },
      {
        "id": "playerCount()",
        "name": "playerCount",
        "signature": "int playerCount()",
        "description": ""
      },
      {
        "id": "maxPlayers()",
        "name": "maxPlayers",
        "signature": "int maxPlayers()",
        "description": ""
      },
      {
        "id": "motd()",
        "name": "motd",
        "signature": "String motd()",
        "description": ""
      },
      {
        "id": "players()",
        "name": "players",
        "signature": "List<PlayerView> players()",
        "description": ""
      },
      {
        "id": "player(java.util.UUID)",
        "name": "player",
        "signature": "Optional<PlayerView> player(UUID id)",
        "description": ""
      },
      {
        "id": "player(java.lang.String)",
        "name": "player",
        "signature": "Optional<PlayerView> player(String name)",
        "description": ""
      },
      {
        "id": "broadcast(java.lang.String)",
        "name": "broadcast",
        "signature": "void broadcast(String message)",
        "description": ""
      },
      {
        "id": "message(java.util.UUID,java.lang.String)",
        "name": "message",
        "signature": "boolean message(UUID player, String message)",
        "description": ""
      },
      {
        "id": "kick(java.util.UUID,java.lang.String)",
        "name": "kick",
        "signature": "boolean kick(UUID player, String reason)",
        "description": ""
      },
      {
        "id": "runCommand(java.lang.String)",
        "name": "runCommand",
        "signature": "void runCommand(String command)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ServerAccess.java",
    "reference": "../../build/docs/api/dev/agility/api/ServerAccess.html"
  },
  {
    "name": "Subscription",
    "qualified": "dev.agility.api.Subscription",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "interface",
    "declaration": "public interface Subscription extends AutoCloseable",
    "description": "",
    "members": [
      {
        "id": "close()",
        "name": "close",
        "signature": "void close()",
        "description": ""
      },
      {
        "id": "isActive()",
        "name": "isActive",
        "signature": "boolean isActive()",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/Subscription.java",
    "reference": "../../build/docs/api/dev/agility/api/Subscription.html"
  },
  {
    "name": "TickCallback",
    "qualified": "dev.agility.api.TickCallback",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface TickCallback",
    "description": "",
    "members": [
      {
        "id": "run(long)",
        "name": "run",
        "signature": "void run(long tick) throws Exception",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/TickCallback.java",
    "reference": "../../build/docs/api/dev/agility/api/TickCallback.html"
  },
  {
    "name": "WorldCallback",
    "qualified": "dev.agility.api.WorldCallback",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface WorldCallback",
    "description": "",
    "members": [
      {
        "id": "changed(boolean)",
        "name": "changed",
        "signature": "void changed(boolean inWorld) throws Exception",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/WorldCallback.java",
    "reference": "../../build/docs/api/dev/agility/api/WorldCallback.html"
  },
  {
    "name": "WorldInfo",
    "qualified": "dev.agility.api.WorldInfo",
    "package": "dev.agility.api",
    "group": "Client",
    "kind": "record",
    "declaration": "public record WorldInfo(boolean available, String dimension, String biome, long dayTime, long day, boolean raining, boolean thundering, boolean singleplayer, String server) extends Record",
    "description": "",
    "members": [
      {
        "id": "EMPTY",
        "name": "EMPTY",
        "signature": "public static final WorldInfo EMPTY",
        "description": ""
      },
      {
        "id": "<init>(boolean,java.lang.String,java.lang.String,long,long,boolean,boolean,boolean,java.lang.String)",
        "name": "WorldInfo",
        "signature": "public WorldInfo(boolean available, String dimension, String biome, long dayTime, long day, boolean raining, boolean thundering, boolean singleplayer, String server)",
        "description": "Creates an instance of a WorldInfo record class."
      },
      {
        "id": "toString()",
        "name": "toString",
        "signature": "public final String toString()",
        "description": "Returns a string representation of this record class. The representation contains the name of the class, followed by the name and value of each of the record components."
      },
      {
        "id": "hashCode()",
        "name": "hashCode",
        "signature": "public final int hashCode()",
        "description": "Returns a hash code value for this object. The value is derived from the hash code of each of the record components."
      },
      {
        "id": "equals(java.lang.Object)",
        "name": "equals",
        "signature": "public final boolean equals(Object o)",
        "description": "Indicates whether some other object is \"equal to\" this one. The objects are equal if the other object is of the same class and if all the record components are equal. Reference components are compared with Objects::equals(Object,Object); primitive components are compared with the compare method from their corresponding wrapper classes."
      },
      {
        "id": "available()",
        "name": "available",
        "signature": "public boolean available()",
        "description": "Returns the value of the available record component."
      },
      {
        "id": "dimension()",
        "name": "dimension",
        "signature": "public String dimension()",
        "description": "Returns the value of the dimension record component."
      },
      {
        "id": "biome()",
        "name": "biome",
        "signature": "public String biome()",
        "description": "Returns the value of the biome record component."
      },
      {
        "id": "dayTime()",
        "name": "dayTime",
        "signature": "public long dayTime()",
        "description": "Returns the value of the dayTime record component."
      },
      {
        "id": "day()",
        "name": "day",
        "signature": "public long day()",
        "description": "Returns the value of the day record component."
      },
      {
        "id": "raining()",
        "name": "raining",
        "signature": "public boolean raining()",
        "description": "Returns the value of the raining record component."
      },
      {
        "id": "thundering()",
        "name": "thundering",
        "signature": "public boolean thundering()",
        "description": "Returns the value of the thundering record component."
      },
      {
        "id": "singleplayer()",
        "name": "singleplayer",
        "signature": "public boolean singleplayer()",
        "description": "Returns the value of the singleplayer record component."
      },
      {
        "id": "server()",
        "name": "server",
        "signature": "public String server()",
        "description": "Returns the value of the server record component."
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/WorldInfo.java",
    "reference": "../../build/docs/api/dev/agility/api/WorldInfo.html"
  },
  {
    "name": "EntityRenderEvent",
    "qualified": "dev.agility.api.event.EntityRenderEvent",
    "package": "dev.agility.api.event",
    "group": "Events",
    "kind": "record",
    "declaration": "public record EntityRenderEvent(Object renderState, Object cameraState, double x, double y, double z, Object poseStack, Object collector) extends Record",
    "description": "",
    "members": [
      {
        "id": "<init>(java.lang.Object,java.lang.Object,double,double,double,java.lang.Object,java.lang.Object)",
        "name": "EntityRenderEvent",
        "signature": "public EntityRenderEvent(Object renderState, Object cameraState, double x, double y, double z, Object poseStack, Object collector)",
        "description": "Creates an instance of a EntityRenderEvent record class."
      },
      {
        "id": "toString()",
        "name": "toString",
        "signature": "public final String toString()",
        "description": "Returns a string representation of this record class. The representation contains the name of the class, followed by the name and value of each of the record components."
      },
      {
        "id": "hashCode()",
        "name": "hashCode",
        "signature": "public final int hashCode()",
        "description": "Returns a hash code value for this object. The value is derived from the hash code of each of the record components."
      },
      {
        "id": "equals(java.lang.Object)",
        "name": "equals",
        "signature": "public final boolean equals(Object o)",
        "description": "Indicates whether some other object is \"equal to\" this one. The objects are equal if the other object is of the same class and if all the record components are equal. Reference components are compared with Objects::equals(Object,Object); primitive components are compared with the compare method from their corresponding wrapper classes."
      },
      {
        "id": "renderState()",
        "name": "renderState",
        "signature": "public Object renderState()",
        "description": "Returns the value of the renderState record component."
      },
      {
        "id": "cameraState()",
        "name": "cameraState",
        "signature": "public Object cameraState()",
        "description": "Returns the value of the cameraState record component."
      },
      {
        "id": "x()",
        "name": "x",
        "signature": "public double x()",
        "description": "Returns the value of the x record component."
      },
      {
        "id": "y()",
        "name": "y",
        "signature": "public double y()",
        "description": "Returns the value of the y record component."
      },
      {
        "id": "z()",
        "name": "z",
        "signature": "public double z()",
        "description": "Returns the value of the z record component."
      },
      {
        "id": "poseStack()",
        "name": "poseStack",
        "signature": "public Object poseStack()",
        "description": "Returns the value of the poseStack record component."
      },
      {
        "id": "collector()",
        "name": "collector",
        "signature": "public Object collector()",
        "description": "Returns the value of the collector record component."
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/event/EntityRenderEvent.java",
    "reference": "../../build/docs/api/dev/agility/api/event/EntityRenderEvent.html"
  },
  {
    "name": "EventCallback",
    "qualified": "dev.agility.api.event.EventCallback",
    "package": "dev.agility.api.event",
    "group": "Events",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface EventCallback<T>",
    "description": "",
    "members": [],
    "source": "../../api/src/main/java/dev/agility/api/event/EventCallback.java",
    "reference": "../../build/docs/api/dev/agility/api/event/EventCallback.html"
  },
  {
    "name": "PacketCallback",
    "qualified": "dev.agility.api.event.PacketCallback",
    "package": "dev.agility.api.event",
    "group": "Events",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface PacketCallback",
    "description": "",
    "members": [
      {
        "id": "onPacket(dev.agility.api.event.PacketEvent)",
        "name": "onPacket",
        "signature": "boolean onPacket(PacketEvent event) throws Exception",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/event/PacketCallback.java",
    "reference": "../../build/docs/api/dev/agility/api/event/PacketCallback.html"
  },
  {
    "name": "PacketEvent",
    "qualified": "dev.agility.api.event.PacketEvent",
    "package": "dev.agility.api.event",
    "group": "Events",
    "kind": "record",
    "declaration": "public record PacketEvent(Object connection, Object packet, boolean outbound) extends Record",
    "description": "",
    "members": [
      {
        "id": "<init>(java.lang.Object,java.lang.Object,boolean)",
        "name": "PacketEvent",
        "signature": "public PacketEvent(Object connection, Object packet, boolean outbound)",
        "description": "Creates an instance of a PacketEvent record class."
      },
      {
        "id": "toString()",
        "name": "toString",
        "signature": "public final String toString()",
        "description": "Returns a string representation of this record class. The representation contains the name of the class, followed by the name and value of each of the record components."
      },
      {
        "id": "hashCode()",
        "name": "hashCode",
        "signature": "public final int hashCode()",
        "description": "Returns a hash code value for this object. The value is derived from the hash code of each of the record components."
      },
      {
        "id": "equals(java.lang.Object)",
        "name": "equals",
        "signature": "public final boolean equals(Object o)",
        "description": "Indicates whether some other object is \"equal to\" this one. The objects are equal if the other object is of the same class and if all the record components are equal. Reference components are compared with Objects::equals(Object,Object); primitive components are compared with the compare method from their corresponding wrapper classes."
      },
      {
        "id": "connection()",
        "name": "connection",
        "signature": "public Object connection()",
        "description": "Returns the value of the connection record component."
      },
      {
        "id": "packet()",
        "name": "packet",
        "signature": "public Object packet()",
        "description": "Returns the value of the packet record component."
      },
      {
        "id": "outbound()",
        "name": "outbound",
        "signature": "public boolean outbound()",
        "description": "Returns the value of the outbound record component."
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/event/PacketEvent.java",
    "reference": "../../build/docs/api/dev/agility/api/event/PacketEvent.html"
  },
  {
    "name": "WorldRenderEvent",
    "qualified": "dev.agility.api.event.WorldRenderEvent",
    "package": "dev.agility.api.event",
    "group": "Events",
    "kind": "record",
    "declaration": "public record WorldRenderEvent(Object renderer, Object camera) extends Record",
    "description": "",
    "members": [
      {
        "id": "<init>(java.lang.Object,java.lang.Object)",
        "name": "WorldRenderEvent",
        "signature": "public WorldRenderEvent(Object renderer, Object camera)",
        "description": "Creates an instance of a WorldRenderEvent record class."
      },
      {
        "id": "toString()",
        "name": "toString",
        "signature": "public final String toString()",
        "description": "Returns a string representation of this record class. The representation contains the name of the class, followed by the name and value of each of the record components."
      },
      {
        "id": "hashCode()",
        "name": "hashCode",
        "signature": "public final int hashCode()",
        "description": "Returns a hash code value for this object. The value is derived from the hash code of each of the record components."
      },
      {
        "id": "equals(java.lang.Object)",
        "name": "equals",
        "signature": "public final boolean equals(Object o)",
        "description": "Indicates whether some other object is \"equal to\" this one. The objects are equal if the other object is of the same class and if all the record components are equal. All components in this record class are compared with Objects::equals(Object,Object)."
      },
      {
        "id": "renderer()",
        "name": "renderer",
        "signature": "public Object renderer()",
        "description": "Returns the value of the renderer record component."
      },
      {
        "id": "camera()",
        "name": "camera",
        "signature": "public Object camera()",
        "description": "Returns the value of the camera record component."
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/event/WorldRenderEvent.java",
    "reference": "../../build/docs/api/dev/agility/api/event/WorldRenderEvent.html"
  },
  {
    "name": "CallbackThread",
    "qualified": "dev.agility.api.thread.CallbackThread",
    "package": "dev.agility.api.thread",
    "group": "Threads",
    "kind": "annotation",
    "declaration": "@Retention(RUNTIME) @Target({METHOD,TYPE}) public @interface CallbackThread",
    "description": "",
    "members": [
      {
        "id": "value()",
        "name": "value",
        "signature": "CallbackThread.Domain value",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/thread/CallbackThread.java",
    "reference": "../../build/docs/api/dev/agility/api/thread/CallbackThread.html"
  },
  {
    "name": "CallbackThread.Domain",
    "qualified": "dev.agility.api.thread.CallbackThread.Domain",
    "package": "dev.agility.api.thread",
    "group": "Threads",
    "kind": "enum",
    "declaration": "public static enum CallbackThread.Domain extends Enum<CallbackThread.Domain>",
    "description": "",
    "members": [
      {
        "id": "CLIENT",
        "name": "CLIENT",
        "signature": "public static final CallbackThread.Domain CLIENT",
        "description": ""
      },
      {
        "id": "RENDER",
        "name": "RENDER",
        "signature": "public static final CallbackThread.Domain RENDER",
        "description": ""
      },
      {
        "id": "PACKET_METHOD",
        "name": "PACKET_METHOD",
        "signature": "public static final CallbackThread.Domain PACKET_METHOD",
        "description": ""
      },
      {
        "id": "TARGET_METHOD",
        "name": "TARGET_METHOD",
        "signature": "public static final CallbackThread.Domain TARGET_METHOD",
        "description": ""
      },
      {
        "id": "STARTUP",
        "name": "STARTUP",
        "signature": "public static final CallbackThread.Domain STARTUP",
        "description": ""
      },
      {
        "id": "SERVER",
        "name": "SERVER",
        "signature": "public static final CallbackThread.Domain SERVER",
        "description": ""
      },
      {
        "id": "values()",
        "name": "values",
        "signature": "public static CallbackThread.Domain[] values()",
        "description": "Returns an array containing the constants of this enum class, in the order they are declared."
      },
      {
        "id": "valueOf(java.lang.String)",
        "name": "valueOf",
        "signature": "public static CallbackThread.Domain valueOf(String name)",
        "description": "Returns the enum constant of this class with the specified name. The string must match exactly an identifier used to declare an enum constant in this class. (Extraneous whitespace characters are not permitted.)"
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/thread/CallbackThread.java",
    "reference": "../../build/docs/api/dev/agility/api/thread/CallbackThread.Domain.html"
  },
  {
    "name": "ClientScheduler",
    "qualified": "dev.agility.api.thread.ClientScheduler",
    "package": "dev.agility.api.thread",
    "group": "Threads",
    "kind": "interface",
    "declaration": "public interface ClientScheduler",
    "description": "",
    "members": [
      {
        "id": "isClientThread()",
        "name": "isClientThread",
        "signature": "boolean isClientThread()",
        "description": ""
      },
      {
        "id": "execute(java.lang.Runnable)",
        "name": "execute",
        "signature": "CompletableFuture<Void> execute(Runnable work)",
        "description": ""
      },
      {
        "id": "submit(java.util.concurrent.Callable)",
        "name": "submit",
        "signature": "<T> CompletableFuture<T> submit(Callable<T> work)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/thread/ClientScheduler.java",
    "reference": "../../build/docs/api/dev/agility/api/thread/ClientScheduler.html"
  },
  {
    "name": "ServerScheduler",
    "qualified": "dev.agility.api.thread.ServerScheduler",
    "package": "dev.agility.api.thread",
    "group": "Threads",
    "kind": "interface",
    "declaration": "public interface ServerScheduler",
    "description": "",
    "members": [
      {
        "id": "isServerThread()",
        "name": "isServerThread",
        "signature": "boolean isServerThread()",
        "description": ""
      },
      {
        "id": "execute(java.lang.Runnable)",
        "name": "execute",
        "signature": "CompletableFuture<Void> execute(Runnable work)",
        "description": ""
      },
      {
        "id": "submit(java.util.concurrent.Callable)",
        "name": "submit",
        "signature": "<T> CompletableFuture<T> submit(Callable<T> work)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/thread/ServerScheduler.java",
    "reference": "../../build/docs/api/dev/agility/api/thread/ServerScheduler.html"
  },
  {
    "name": "ThreadConfined",
    "qualified": "dev.agility.api.thread.ThreadConfined",
    "package": "dev.agility.api.thread",
    "group": "Threads",
    "kind": "annotation",
    "declaration": "@Retention(RUNTIME) @Target({TYPE,METHOD}) public @interface ThreadConfined",
    "description": "",
    "members": [
      {
        "id": "value()",
        "name": "value",
        "signature": "CallbackThread.Domain value",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/thread/ThreadConfined.java",
    "reference": "../../build/docs/api/dev/agility/api/thread/ThreadConfined.html"
  },
  {
    "name": "ThreadGuard",
    "qualified": "dev.agility.api.thread.ThreadGuard",
    "package": "dev.agility.api.thread",
    "group": "Threads",
    "kind": "class",
    "declaration": "public final class ThreadGuard extends Object",
    "description": "",
    "members": [
      {
        "id": "<init>(java.lang.String)",
        "name": "ThreadGuard",
        "signature": "public ThreadGuard(String operation)",
        "description": ""
      },
      {
        "id": "isOwnerThread()",
        "name": "isOwnerThread",
        "signature": "public boolean isOwnerThread()",
        "description": ""
      },
      {
        "id": "check()",
        "name": "check",
        "signature": "public void check()",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/thread/ThreadGuard.java",
    "reference": "../../build/docs/api/dev/agility/api/thread/ThreadGuard.html"
  },
  {
    "name": "AgilityBootstrap",
    "qualified": "dev.agility.api.transform.AgilityBootstrap",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "interface",
    "declaration": "public interface AgilityBootstrap",
    "description": "",
    "members": [
      {
        "id": "onBootstrap(dev.agility.api.transform.BootstrapContext)",
        "name": "onBootstrap",
        "signature": "void onBootstrap(BootstrapContext context) throws Exception",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/AgilityBootstrap.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/AgilityBootstrap.html"
  },
  {
    "name": "BootstrapContext",
    "qualified": "dev.agility.api.transform.BootstrapContext",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "interface",
    "declaration": "public interface BootstrapContext",
    "description": "",
    "members": [
      {
        "id": "modId()",
        "name": "modId",
        "signature": "String modId()",
        "description": ""
      },
      {
        "id": "minecraftVersion()",
        "name": "minecraftVersion",
        "signature": "String minecraftVersion()",
        "description": ""
      },
      {
        "id": "resolveMethod(java.lang.String)",
        "name": "resolveMethod",
        "signature": "MethodTarget resolveMethod(String alias)",
        "description": ""
      },
      {
        "id": "resolveField(java.lang.String)",
        "name": "resolveField",
        "signature": "default FieldTarget resolveField(String alias)",
        "description": ""
      },
      {
        "id": "hook(java.lang.String,dev.agility.api.transform.MethodTarget,dev.agility.api.transform.InjectionSite,dev.agility.api.transform.HookOrder,java.lang.Runnable)",
        "name": "hook",
        "signature": "default void hook(String name, MethodTarget target, InjectionSite site, HookOrder order, Runnable callback)",
        "description": ""
      },
      {
        "id": "hook(java.lang.String,dev.agility.api.transform.MethodTarget,dev.agility.api.transform.InjectionSite,java.lang.Runnable)",
        "name": "hook",
        "signature": "default void hook(String name, MethodTarget target, InjectionSite site, Runnable callback)",
        "description": ""
      },
      {
        "id": "capture(java.lang.String,dev.agility.api.transform.MethodTarget,dev.agility.api.transform.InjectionSite,java.util.List,dev.agility.api.transform.HookOrder,dev.agility.api.transform.InstructionCallback)",
        "name": "capture",
        "signature": "default void capture(String name, MethodTarget target, InjectionSite site, List<LocalCapture> locals, HookOrder order, InstructionCallback callback)",
        "description": ""
      },
      {
        "id": "capture(java.lang.String,dev.agility.api.transform.MethodTarget,dev.agility.api.transform.InjectionSite,java.util.List,dev.agility.api.transform.InstructionCallback)",
        "name": "capture",
        "signature": "default void capture(String name, MethodTarget target, InjectionSite site, List<LocalCapture> locals, InstructionCallback callback)",
        "description": ""
      },
      {
        "id": "redirect(java.lang.String,dev.agility.api.transform.MethodTarget,dev.agility.api.transform.InjectionSite,dev.agility.api.transform.HookOrder,dev.agility.api.transform.RedirectCallback)",
        "name": "redirect",
        "signature": "default void redirect(String name, MethodTarget target, InjectionSite site, HookOrder order, RedirectCallback callback)",
        "description": ""
      },
      {
        "id": "redirect(java.lang.String,dev.agility.api.transform.MethodTarget,dev.agility.api.transform.InjectionSite,dev.agility.api.transform.RedirectCallback)",
        "name": "redirect",
        "signature": "default void redirect(String name, MethodTarget target, InjectionSite site, RedirectCallback callback)",
        "description": ""
      },
      {
        "id": "hook(java.lang.String,dev.agility.api.transform.MethodTarget,dev.agility.api.transform.HookPoint,java.lang.Runnable)",
        "name": "hook",
        "signature": "void hook(String name, MethodTarget target, HookPoint point, Runnable callback)",
        "description": ""
      },
      {
        "id": "hook(java.lang.String,dev.agility.api.transform.MethodTarget,dev.agility.api.transform.HookPoint,dev.agility.api.transform.HookOrder,java.lang.Runnable)",
        "name": "hook",
        "signature": "default void hook(String name, MethodTarget target, HookPoint point, HookOrder order, Runnable callback)",
        "description": ""
      },
      {
        "id": "inject(java.lang.String,dev.agility.api.transform.MethodTarget,dev.agility.api.transform.InjectionCallback)",
        "name": "inject",
        "signature": "default void inject(String name, MethodTarget target, InjectionCallback callback)",
        "description": ""
      },
      {
        "id": "inject(java.lang.String,dev.agility.api.transform.MethodTarget,dev.agility.api.transform.HookOrder,dev.agility.api.transform.InjectionCallback)",
        "name": "inject",
        "signature": "default void inject(String name, MethodTarget target, HookOrder order, InjectionCallback callback)",
        "description": ""
      },
      {
        "id": "modifyArgument(java.lang.String,dev.agility.api.transform.MethodTarget,int,dev.agility.api.transform.ValueModifier)",
        "name": "modifyArgument",
        "signature": "default void modifyArgument(String name, MethodTarget target, int index, ValueModifier callback)",
        "description": ""
      },
      {
        "id": "modifyArgument(java.lang.String,dev.agility.api.transform.MethodTarget,int,dev.agility.api.transform.HookOrder,dev.agility.api.transform.ValueModifier)",
        "name": "modifyArgument",
        "signature": "default void modifyArgument(String name, MethodTarget target, int index, HookOrder order, ValueModifier callback)",
        "description": ""
      },
      {
        "id": "modifyReturn(java.lang.String,dev.agility.api.transform.MethodTarget,dev.agility.api.transform.ValueModifier)",
        "name": "modifyReturn",
        "signature": "default void modifyReturn(String name, MethodTarget target, ValueModifier callback)",
        "description": ""
      },
      {
        "id": "modifyReturn(java.lang.String,dev.agility.api.transform.MethodTarget,dev.agility.api.transform.HookOrder,dev.agility.api.transform.ValueModifier)",
        "name": "modifyReturn",
        "signature": "default void modifyReturn(String name, MethodTarget target, HookOrder order, ValueModifier callback)",
        "description": ""
      },
      {
        "id": "accessor(dev.agility.api.transform.FieldTarget)",
        "name": "accessor",
        "signature": "default FieldAccessor accessor(FieldTarget target)",
        "description": ""
      },
      {
        "id": "invoker(dev.agility.api.transform.MethodTarget)",
        "name": "invoker",
        "signature": "default MethodInvoker invoker(MethodTarget target)",
        "description": ""
      },
      {
        "id": "modifyArgument(java.lang.String,dev.agility.api.transform.MethodTarget,int,java.lang.Class,dev.agility.api.transform.TypedValueModifier)",
        "name": "modifyArgument",
        "signature": "default <T> void modifyArgument(String name, MethodTarget target, int index, Class<T> type, TypedValueModifier<T> callback)",
        "description": ""
      },
      {
        "id": "modifyArgument(java.lang.String,dev.agility.api.transform.MethodTarget,int,dev.agility.api.transform.HookOrder,java.lang.Class,dev.agility.api.transform.TypedValueModifier)",
        "name": "modifyArgument",
        "signature": "default <T> void modifyArgument(String name, MethodTarget target, int index, HookOrder order, Class<T> type, TypedValueModifier<T> callback)",
        "description": ""
      },
      {
        "id": "modifyReturn(java.lang.String,dev.agility.api.transform.MethodTarget,java.lang.Class,dev.agility.api.transform.TypedValueModifier)",
        "name": "modifyReturn",
        "signature": "default <T> void modifyReturn(String name, MethodTarget target, Class<T> type, TypedValueModifier<T> callback)",
        "description": ""
      },
      {
        "id": "modifyReturn(java.lang.String,dev.agility.api.transform.MethodTarget,dev.agility.api.transform.HookOrder,java.lang.Class,dev.agility.api.transform.TypedValueModifier)",
        "name": "modifyReturn",
        "signature": "default <T> void modifyReturn(String name, MethodTarget target, HookOrder order, Class<T> type, TypedValueModifier<T> callback)",
        "description": ""
      },
      {
        "id": "accessor(dev.agility.api.transform.FieldTarget,java.lang.Class)",
        "name": "accessor",
        "signature": "default <T> TypedFieldAccessor<T> accessor(FieldTarget target, Class<T> type)",
        "description": ""
      },
      {
        "id": "invoker(dev.agility.api.transform.MethodTarget,java.lang.Class)",
        "name": "invoker",
        "signature": "default <T> TypedMethodInvoker<T> invoker(MethodTarget target, Class<T> type)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/BootstrapContext.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/BootstrapContext.html"
  },
  {
    "name": "FieldAccessor",
    "qualified": "dev.agility.api.transform.FieldAccessor",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "interface",
    "declaration": "public interface FieldAccessor",
    "description": "",
    "members": [
      {
        "id": "get(java.lang.Object)",
        "name": "get",
        "signature": "Object get(Object receiver)",
        "description": ""
      },
      {
        "id": "set(java.lang.Object,java.lang.Object)",
        "name": "set",
        "signature": "void set(Object receiver, Object value)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/FieldAccessor.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/FieldAccessor.html"
  },
  {
    "name": "FieldTarget",
    "qualified": "dev.agility.api.transform.FieldTarget",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "record",
    "declaration": "public record FieldTarget(String className, String fieldName, String descriptor) extends Record",
    "description": "",
    "members": [
      {
        "id": "<init>(java.lang.String,java.lang.String,java.lang.String)",
        "name": "FieldTarget",
        "signature": "public FieldTarget(String className, String fieldName, String descriptor)",
        "description": "Creates an instance of a FieldTarget record class."
      },
      {
        "id": "toString()",
        "name": "toString",
        "signature": "public final String toString()",
        "description": "Returns a string representation of this record class. The representation contains the name of the class, followed by the name and value of each of the record components."
      },
      {
        "id": "hashCode()",
        "name": "hashCode",
        "signature": "public final int hashCode()",
        "description": "Returns a hash code value for this object. The value is derived from the hash code of each of the record components."
      },
      {
        "id": "equals(java.lang.Object)",
        "name": "equals",
        "signature": "public final boolean equals(Object o)",
        "description": "Indicates whether some other object is \"equal to\" this one. The objects are equal if the other object is of the same class and if all the record components are equal. All components in this record class are compared with Objects::equals(Object,Object)."
      },
      {
        "id": "className()",
        "name": "className",
        "signature": "public String className()",
        "description": "Returns the value of the className record component."
      },
      {
        "id": "fieldName()",
        "name": "fieldName",
        "signature": "public String fieldName()",
        "description": "Returns the value of the fieldName record component."
      },
      {
        "id": "descriptor()",
        "name": "descriptor",
        "signature": "public String descriptor()",
        "description": "Returns the value of the descriptor record component."
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/FieldTarget.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/FieldTarget.html"
  },
  {
    "name": "HookOrder",
    "qualified": "dev.agility.api.transform.HookOrder",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "record",
    "declaration": "public record HookOrder(int priority) extends Record",
    "description": "",
    "members": [
      {
        "id": "DEFAULT",
        "name": "DEFAULT",
        "signature": "public static final HookOrder DEFAULT",
        "description": ""
      },
      {
        "id": "<init>(int)",
        "name": "HookOrder",
        "signature": "public HookOrder(int priority)",
        "description": "Creates an instance of a HookOrder record class."
      },
      {
        "id": "toString()",
        "name": "toString",
        "signature": "public final String toString()",
        "description": "Returns a string representation of this record class. The representation contains the name of the class, followed by the name and value of each of the record components."
      },
      {
        "id": "hashCode()",
        "name": "hashCode",
        "signature": "public final int hashCode()",
        "description": "Returns a hash code value for this object. The value is derived from the hash code of each of the record components."
      },
      {
        "id": "equals(java.lang.Object)",
        "name": "equals",
        "signature": "public final boolean equals(Object o)",
        "description": "Indicates whether some other object is \"equal to\" this one. The objects are equal if the other object is of the same class and if all the record components are equal. All components in this record class are compared with the compare method from their corresponding wrapper classes."
      },
      {
        "id": "priority()",
        "name": "priority",
        "signature": "public int priority()",
        "description": "Returns the value of the priority record component."
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/HookOrder.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/HookOrder.html"
  },
  {
    "name": "HookPoint",
    "qualified": "dev.agility.api.transform.HookPoint",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "enum",
    "declaration": "public enum HookPoint extends Enum<HookPoint>",
    "description": "",
    "members": [
      {
        "id": "HEAD",
        "name": "HEAD",
        "signature": "public static final HookPoint HEAD",
        "description": ""
      },
      {
        "id": "RETURN",
        "name": "RETURN",
        "signature": "public static final HookPoint RETURN",
        "description": ""
      },
      {
        "id": "values()",
        "name": "values",
        "signature": "public static HookPoint[] values()",
        "description": "Returns an array containing the constants of this enum class, in the order they are declared."
      },
      {
        "id": "valueOf(java.lang.String)",
        "name": "valueOf",
        "signature": "public static HookPoint valueOf(String name)",
        "description": "Returns the enum constant of this class with the specified name. The string must match exactly an identifier used to declare an enum constant in this class. (Extraneous whitespace characters are not permitted.)"
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/HookPoint.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/HookPoint.html"
  },
  {
    "name": "InjectionCallback",
    "qualified": "dev.agility.api.transform.InjectionCallback",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface InjectionCallback",
    "description": "",
    "members": [
      {
        "id": "inject(dev.agility.api.transform.InjectionContext)",
        "name": "inject",
        "signature": "void inject(InjectionContext context) throws Exception",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/InjectionCallback.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/InjectionCallback.html"
  },
  {
    "name": "InjectionContext",
    "qualified": "dev.agility.api.transform.InjectionContext",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "class",
    "declaration": "public final class InjectionContext extends Object",
    "description": "",
    "members": [
      {
        "id": "<init>(java.lang.Object,java.lang.Object[])",
        "name": "InjectionContext",
        "signature": "public InjectionContext(Object receiver, Object[] arguments)",
        "description": ""
      },
      {
        "id": "receiver()",
        "name": "receiver",
        "signature": "public Object receiver()",
        "description": ""
      },
      {
        "id": "receiver(java.lang.Class)",
        "name": "receiver",
        "signature": "public <T> T receiver(Class<T> type)",
        "description": ""
      },
      {
        "id": "argumentCount()",
        "name": "argumentCount",
        "signature": "public int argumentCount()",
        "description": ""
      },
      {
        "id": "argument(int)",
        "name": "argument",
        "signature": "public Object argument(int index)",
        "description": ""
      },
      {
        "id": "argument(int,java.lang.Class)",
        "name": "argument",
        "signature": "public <T> T argument(int index, Class<T> type)",
        "description": ""
      },
      {
        "id": "cancel()",
        "name": "cancel",
        "signature": "public void cancel()",
        "description": ""
      },
      {
        "id": "cancel(java.lang.Object)",
        "name": "cancel",
        "signature": "public void cancel(Object value)",
        "description": ""
      },
      {
        "id": "cancelled()",
        "name": "cancelled",
        "signature": "public boolean cancelled()",
        "description": ""
      },
      {
        "id": "returnValue()",
        "name": "returnValue",
        "signature": "public Object returnValue()",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/InjectionContext.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/InjectionContext.html"
  },
  {
    "name": "InjectionSite",
    "qualified": "dev.agility.api.transform.InjectionSite",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "record",
    "declaration": "public record InjectionSite(InjectionSite.Kind kind, MethodTarget method, FieldTarget field, InjectionSite.FieldOperation operation, Object constant, int ordinal, InjectionSite.Shift shift) extends Record",
    "description": "",
    "members": [
      {
        "id": "<init>(dev.agility.api.transform.InjectionSite.Kind,dev.agility.api.transform.MethodTarget,dev.agility.api.transform.FieldTarget,dev.agility.api.transform.InjectionSite.FieldOperation,java.lang.Object,int,dev.agility.api.transform.InjectionSite.Shift)",
        "name": "InjectionSite",
        "signature": "public InjectionSite(InjectionSite.Kind kind, MethodTarget method, FieldTarget field, InjectionSite.FieldOperation operation, Object constant, int ordinal, InjectionSite.Shift shift)",
        "description": "Creates an instance of a InjectionSite record class."
      },
      {
        "id": "head()",
        "name": "head",
        "signature": "public static InjectionSite head()",
        "description": ""
      },
      {
        "id": "returns()",
        "name": "returns",
        "signature": "public static InjectionSite returns()",
        "description": ""
      },
      {
        "id": "tail()",
        "name": "tail",
        "signature": "public static InjectionSite tail()",
        "description": ""
      },
      {
        "id": "invoke(dev.agility.api.transform.MethodTarget)",
        "name": "invoke",
        "signature": "public static InjectionSite invoke(MethodTarget method)",
        "description": ""
      },
      {
        "id": "field(dev.agility.api.transform.FieldTarget,dev.agility.api.transform.InjectionSite.FieldOperation)",
        "name": "field",
        "signature": "public static InjectionSite field(FieldTarget field, InjectionSite.FieldOperation operation)",
        "description": ""
      },
      {
        "id": "constant(java.lang.Object)",
        "name": "constant",
        "signature": "public static InjectionSite constant(Object value)",
        "description": ""
      },
      {
        "id": "ordinal(int)",
        "name": "ordinal",
        "signature": "public InjectionSite ordinal(int value)",
        "description": ""
      },
      {
        "id": "after()",
        "name": "after",
        "signature": "public InjectionSite after()",
        "description": ""
      },
      {
        "id": "toString()",
        "name": "toString",
        "signature": "public final String toString()",
        "description": "Returns a string representation of this record class. The representation contains the name of the class, followed by the name and value of each of the record components."
      },
      {
        "id": "hashCode()",
        "name": "hashCode",
        "signature": "public final int hashCode()",
        "description": "Returns a hash code value for this object. The value is derived from the hash code of each of the record components."
      },
      {
        "id": "equals(java.lang.Object)",
        "name": "equals",
        "signature": "public final boolean equals(Object o)",
        "description": "Indicates whether some other object is \"equal to\" this one. The objects are equal if the other object is of the same class and if all the record components are equal. Reference components are compared with Objects::equals(Object,Object); primitive components are compared with the compare method from their corresponding wrapper classes."
      },
      {
        "id": "kind()",
        "name": "kind",
        "signature": "public InjectionSite.Kind kind()",
        "description": "Returns the value of the kind record component."
      },
      {
        "id": "method()",
        "name": "method",
        "signature": "public MethodTarget method()",
        "description": "Returns the value of the method record component."
      },
      {
        "id": "field()",
        "name": "field",
        "signature": "public FieldTarget field()",
        "description": "Returns the value of the field record component."
      },
      {
        "id": "operation()",
        "name": "operation",
        "signature": "public InjectionSite.FieldOperation operation()",
        "description": "Returns the value of the operation record component."
      },
      {
        "id": "constant()",
        "name": "constant",
        "signature": "public Object constant()",
        "description": "Returns the value of the constant record component."
      },
      {
        "id": "ordinal()",
        "name": "ordinal",
        "signature": "public int ordinal()",
        "description": "Returns the value of the ordinal record component."
      },
      {
        "id": "shift()",
        "name": "shift",
        "signature": "public InjectionSite.Shift shift()",
        "description": "Returns the value of the shift record component."
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/InjectionSite.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/InjectionSite.html"
  },
  {
    "name": "InjectionSite.FieldOperation",
    "qualified": "dev.agility.api.transform.InjectionSite.FieldOperation",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "enum",
    "declaration": "public static enum InjectionSite.FieldOperation extends Enum<InjectionSite.FieldOperation>",
    "description": "",
    "members": [
      {
        "id": "READ",
        "name": "READ",
        "signature": "public static final InjectionSite.FieldOperation READ",
        "description": ""
      },
      {
        "id": "WRITE",
        "name": "WRITE",
        "signature": "public static final InjectionSite.FieldOperation WRITE",
        "description": ""
      },
      {
        "id": "values()",
        "name": "values",
        "signature": "public static InjectionSite.FieldOperation[] values()",
        "description": "Returns an array containing the constants of this enum class, in the order they are declared."
      },
      {
        "id": "valueOf(java.lang.String)",
        "name": "valueOf",
        "signature": "public static InjectionSite.FieldOperation valueOf(String name)",
        "description": "Returns the enum constant of this class with the specified name. The string must match exactly an identifier used to declare an enum constant in this class. (Extraneous whitespace characters are not permitted.)"
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/InjectionSite.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/InjectionSite.FieldOperation.html"
  },
  {
    "name": "InjectionSite.Kind",
    "qualified": "dev.agility.api.transform.InjectionSite.Kind",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "enum",
    "declaration": "public static enum InjectionSite.Kind extends Enum<InjectionSite.Kind>",
    "description": "",
    "members": [
      {
        "id": "HEAD",
        "name": "HEAD",
        "signature": "public static final InjectionSite.Kind HEAD",
        "description": ""
      },
      {
        "id": "RETURN",
        "name": "RETURN",
        "signature": "public static final InjectionSite.Kind RETURN",
        "description": ""
      },
      {
        "id": "TAIL",
        "name": "TAIL",
        "signature": "public static final InjectionSite.Kind TAIL",
        "description": ""
      },
      {
        "id": "INVOKE",
        "name": "INVOKE",
        "signature": "public static final InjectionSite.Kind INVOKE",
        "description": ""
      },
      {
        "id": "FIELD",
        "name": "FIELD",
        "signature": "public static final InjectionSite.Kind FIELD",
        "description": ""
      },
      {
        "id": "CONSTANT",
        "name": "CONSTANT",
        "signature": "public static final InjectionSite.Kind CONSTANT",
        "description": ""
      },
      {
        "id": "values()",
        "name": "values",
        "signature": "public static InjectionSite.Kind[] values()",
        "description": "Returns an array containing the constants of this enum class, in the order they are declared."
      },
      {
        "id": "valueOf(java.lang.String)",
        "name": "valueOf",
        "signature": "public static InjectionSite.Kind valueOf(String name)",
        "description": "Returns the enum constant of this class with the specified name. The string must match exactly an identifier used to declare an enum constant in this class. (Extraneous whitespace characters are not permitted.)"
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/InjectionSite.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/InjectionSite.Kind.html"
  },
  {
    "name": "InjectionSite.Shift",
    "qualified": "dev.agility.api.transform.InjectionSite.Shift",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "enum",
    "declaration": "public static enum InjectionSite.Shift extends Enum<InjectionSite.Shift>",
    "description": "",
    "members": [
      {
        "id": "BEFORE",
        "name": "BEFORE",
        "signature": "public static final InjectionSite.Shift BEFORE",
        "description": ""
      },
      {
        "id": "AFTER",
        "name": "AFTER",
        "signature": "public static final InjectionSite.Shift AFTER",
        "description": ""
      },
      {
        "id": "values()",
        "name": "values",
        "signature": "public static InjectionSite.Shift[] values()",
        "description": "Returns an array containing the constants of this enum class, in the order they are declared."
      },
      {
        "id": "valueOf(java.lang.String)",
        "name": "valueOf",
        "signature": "public static InjectionSite.Shift valueOf(String name)",
        "description": "Returns the enum constant of this class with the specified name. The string must match exactly an identifier used to declare an enum constant in this class. (Extraneous whitespace characters are not permitted.)"
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/InjectionSite.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/InjectionSite.Shift.html"
  },
  {
    "name": "InstructionCallback",
    "qualified": "dev.agility.api.transform.InstructionCallback",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface InstructionCallback",
    "description": "",
    "members": [
      {
        "id": "at(dev.agility.api.transform.InstructionContext)",
        "name": "at",
        "signature": "void at(InstructionContext context) throws Exception",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/InstructionCallback.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/InstructionCallback.html"
  },
  {
    "name": "InstructionContext",
    "qualified": "dev.agility.api.transform.InstructionContext",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "class",
    "declaration": "public final class InstructionContext extends Object",
    "description": "",
    "members": [
      {
        "id": "<init>(java.lang.Object,int[],java.lang.Object[])",
        "name": "InstructionContext",
        "signature": "public InstructionContext(Object receiver, int[] slots, Object[] values)",
        "description": ""
      },
      {
        "id": "<init>(java.lang.Object,int[],java.lang.Object[],java.lang.Class[])",
        "name": "InstructionContext",
        "signature": "public InstructionContext(Object receiver, int[] slots, Object[] values, Class<?>[] types)",
        "description": ""
      },
      {
        "id": "receiver()",
        "name": "receiver",
        "signature": "public Object receiver()",
        "description": ""
      },
      {
        "id": "receiver(java.lang.Class)",
        "name": "receiver",
        "signature": "public <T> T receiver(Class<T> type)",
        "description": ""
      },
      {
        "id": "localCount()",
        "name": "localCount",
        "signature": "public int localCount()",
        "description": ""
      },
      {
        "id": "local(int)",
        "name": "local",
        "signature": "public Object local(int slot)",
        "description": ""
      },
      {
        "id": "local(int,java.lang.Class)",
        "name": "local",
        "signature": "public <T> T local(int slot, Class<T> type)",
        "description": ""
      },
      {
        "id": "setLocal(int,java.lang.Object)",
        "name": "setLocal",
        "signature": "public void setLocal(int slot, Object value)",
        "description": ""
      },
      {
        "id": "discardChanges()",
        "name": "discardChanges",
        "signature": "public void discardChanges()",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/InstructionContext.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/InstructionContext.html"
  },
  {
    "name": "LocalCapture",
    "qualified": "dev.agility.api.transform.LocalCapture",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "record",
    "declaration": "public record LocalCapture(int slot, String descriptor) extends Record",
    "description": "",
    "members": [
      {
        "id": "<init>(int,java.lang.String)",
        "name": "LocalCapture",
        "signature": "public LocalCapture(int slot, String descriptor)",
        "description": "Creates an instance of a LocalCapture record class."
      },
      {
        "id": "toString()",
        "name": "toString",
        "signature": "public final String toString()",
        "description": "Returns a string representation of this record class. The representation contains the name of the class, followed by the name and value of each of the record components."
      },
      {
        "id": "hashCode()",
        "name": "hashCode",
        "signature": "public final int hashCode()",
        "description": "Returns a hash code value for this object. The value is derived from the hash code of each of the record components."
      },
      {
        "id": "equals(java.lang.Object)",
        "name": "equals",
        "signature": "public final boolean equals(Object o)",
        "description": "Indicates whether some other object is \"equal to\" this one. The objects are equal if the other object is of the same class and if all the record components are equal. Reference components are compared with Objects::equals(Object,Object); primitive components are compared with the compare method from their corresponding wrapper classes."
      },
      {
        "id": "slot()",
        "name": "slot",
        "signature": "public int slot()",
        "description": "Returns the value of the slot record component."
      },
      {
        "id": "descriptor()",
        "name": "descriptor",
        "signature": "public String descriptor()",
        "description": "Returns the value of the descriptor record component."
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/LocalCapture.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/LocalCapture.html"
  },
  {
    "name": "MethodInvoker",
    "qualified": "dev.agility.api.transform.MethodInvoker",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface MethodInvoker",
    "description": "",
    "members": [
      {
        "id": "invoke(java.lang.Object,java.lang.Object...)",
        "name": "invoke",
        "signature": "Object invoke(Object receiver, Object... arguments) throws Throwable",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/MethodInvoker.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/MethodInvoker.html"
  },
  {
    "name": "MethodTarget",
    "qualified": "dev.agility.api.transform.MethodTarget",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "record",
    "declaration": "public record MethodTarget(String className, String methodName, String descriptor) extends Record",
    "description": "",
    "members": [
      {
        "id": "<init>(java.lang.String,java.lang.String,java.lang.String)",
        "name": "MethodTarget",
        "signature": "public MethodTarget(String className, String methodName, String descriptor)",
        "description": "Creates an instance of a MethodTarget record class."
      },
      {
        "id": "toString()",
        "name": "toString",
        "signature": "public final String toString()",
        "description": "Returns a string representation of this record class. The representation contains the name of the class, followed by the name and value of each of the record components."
      },
      {
        "id": "hashCode()",
        "name": "hashCode",
        "signature": "public final int hashCode()",
        "description": "Returns a hash code value for this object. The value is derived from the hash code of each of the record components."
      },
      {
        "id": "equals(java.lang.Object)",
        "name": "equals",
        "signature": "public final boolean equals(Object o)",
        "description": "Indicates whether some other object is \"equal to\" this one. The objects are equal if the other object is of the same class and if all the record components are equal. All components in this record class are compared with Objects::equals(Object,Object)."
      },
      {
        "id": "className()",
        "name": "className",
        "signature": "public String className()",
        "description": "Returns the value of the className record component."
      },
      {
        "id": "methodName()",
        "name": "methodName",
        "signature": "public String methodName()",
        "description": "Returns the value of the methodName record component."
      },
      {
        "id": "descriptor()",
        "name": "descriptor",
        "signature": "public String descriptor()",
        "description": "Returns the value of the descriptor record component."
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/MethodTarget.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/MethodTarget.html"
  },
  {
    "name": "RedirectCallback",
    "qualified": "dev.agility.api.transform.RedirectCallback",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface RedirectCallback",
    "description": "",
    "members": [
      {
        "id": "redirect(dev.agility.api.transform.RedirectContext)",
        "name": "redirect",
        "signature": "Object redirect(RedirectContext context) throws Exception",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/RedirectCallback.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/RedirectCallback.html"
  },
  {
    "name": "RedirectContext",
    "qualified": "dev.agility.api.transform.RedirectContext",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "class",
    "declaration": "public final class RedirectContext extends Object",
    "description": "",
    "members": [
      {
        "id": "<init>(java.lang.Object,java.lang.Object[])",
        "name": "RedirectContext",
        "signature": "public RedirectContext(Object receiver, Object[] arguments)",
        "description": ""
      },
      {
        "id": "receiver()",
        "name": "receiver",
        "signature": "public Object receiver()",
        "description": ""
      },
      {
        "id": "receiver(java.lang.Class)",
        "name": "receiver",
        "signature": "public <T> T receiver(Class<T> type)",
        "description": ""
      },
      {
        "id": "argumentCount()",
        "name": "argumentCount",
        "signature": "public int argumentCount()",
        "description": ""
      },
      {
        "id": "argument(int)",
        "name": "argument",
        "signature": "public Object argument(int index)",
        "description": ""
      },
      {
        "id": "argument(int,java.lang.Class)",
        "name": "argument",
        "signature": "public <T> T argument(int index, Class<T> type)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/RedirectContext.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/RedirectContext.html"
  },
  {
    "name": "TypedFieldAccessor",
    "qualified": "dev.agility.api.transform.TypedFieldAccessor",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "interface",
    "declaration": "public interface TypedFieldAccessor<T>",
    "description": "",
    "members": [
      {
        "id": "get(java.lang.Object)",
        "name": "get",
        "signature": "T get(Object receiver)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/TypedFieldAccessor.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/TypedFieldAccessor.html"
  },
  {
    "name": "TypedMethodInvoker",
    "qualified": "dev.agility.api.transform.TypedMethodInvoker",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface TypedMethodInvoker<T>",
    "description": "",
    "members": [
      {
        "id": "invoke(java.lang.Object,java.lang.Object...)",
        "name": "invoke",
        "signature": "T invoke(Object receiver, Object... arguments) throws Throwable",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/TypedMethodInvoker.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/TypedMethodInvoker.html"
  },
  {
    "name": "TypedValueModifier",
    "qualified": "dev.agility.api.transform.TypedValueModifier",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface TypedValueModifier<T>",
    "description": "",
    "members": [],
    "source": "../../api/src/main/java/dev/agility/api/transform/TypedValueModifier.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/TypedValueModifier.html"
  },
  {
    "name": "ValueModifier",
    "qualified": "dev.agility.api.transform.ValueModifier",
    "package": "dev.agility.api.transform",
    "group": "Transformations",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface ValueModifier",
    "description": "",
    "members": [
      {
        "id": "modify(java.lang.Object)",
        "name": "modify",
        "signature": "Object modify(Object original) throws Exception",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/transform/ValueModifier.java",
    "reference": "../../build/docs/api/dev/agility/api/transform/ValueModifier.html"
  },
  {
    "name": "Animation",
    "qualified": "dev.agility.api.ui.Animation",
    "package": "dev.agility.api.ui",
    "group": "UI",
    "kind": "class",
    "declaration": "public final class Animation extends Object",
    "description": "",
    "members": [
      {
        "id": "<init>(float)",
        "name": "Animation",
        "signature": "public Animation(float value)",
        "description": ""
      },
      {
        "id": "reducedMotion()",
        "name": "reducedMotion",
        "signature": "public static boolean reducedMotion()",
        "description": ""
      },
      {
        "id": "duration(int)",
        "name": "duration",
        "signature": "public Animation duration(int millis)",
        "description": ""
      },
      {
        "id": "easing(dev.agility.api.ui.Easing)",
        "name": "easing",
        "signature": "public Animation easing(Easing easing)",
        "description": ""
      },
      {
        "id": "to(float)",
        "name": "to",
        "signature": "public Animation to(float target)",
        "description": ""
      },
      {
        "id": "snap(float)",
        "name": "snap",
        "signature": "public Animation snap(float value)",
        "description": ""
      },
      {
        "id": "value()",
        "name": "value",
        "signature": "public float value()",
        "description": ""
      },
      {
        "id": "target()",
        "name": "target",
        "signature": "public float target()",
        "description": ""
      },
      {
        "id": "running()",
        "name": "running",
        "signature": "public boolean running()",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ui/Animation.java",
    "reference": "../../build/docs/api/dev/agility/api/ui/Animation.html"
  },
  {
    "name": "Bitmap",
    "qualified": "dev.agility.api.ui.Bitmap",
    "package": "dev.agility.api.ui",
    "group": "UI",
    "kind": "class",
    "declaration": "public final class Bitmap extends Object",
    "description": "",
    "members": [
      {
        "id": "<init>(int,int,int[])",
        "name": "Bitmap",
        "signature": "public Bitmap(int width, int height, int[] argb)",
        "description": ""
      },
      {
        "id": "filled(int,int,int)",
        "name": "filled",
        "signature": "public static Bitmap filled(int width, int height, int argb)",
        "description": ""
      },
      {
        "id": "width()",
        "name": "width",
        "signature": "public int width()",
        "description": ""
      },
      {
        "id": "height()",
        "name": "height",
        "signature": "public int height()",
        "description": ""
      },
      {
        "id": "pixel(int,int)",
        "name": "pixel",
        "signature": "public int pixel(int x, int y)",
        "description": ""
      },
      {
        "id": "pixels()",
        "name": "pixels",
        "signature": "public int[] pixels()",
        "description": ""
      },
      {
        "id": "crop(int,int,int,int)",
        "name": "crop",
        "signature": "public Bitmap crop(int x, int y, int cropWidth, int cropHeight)",
        "description": ""
      },
      {
        "id": "scaled(int,int)",
        "name": "scaled",
        "signature": "public Bitmap scaled(int newWidth, int newHeight)",
        "description": ""
      },
      {
        "id": "draw(dev.agility.api.ui.Bitmap,int,int)",
        "name": "draw",
        "signature": "public Bitmap draw(Bitmap source, int x, int y)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ui/Bitmap.java",
    "reference": "../../build/docs/api/dev/agility/api/ui/Bitmap.html"
  },
  {
    "name": "Canvas",
    "qualified": "dev.agility.api.ui.Canvas",
    "package": "dev.agility.api.ui",
    "group": "UI",
    "kind": "interface",
    "declaration": "public interface Canvas",
    "description": "",
    "members": [
      {
        "id": "width()",
        "name": "width",
        "signature": "int width()",
        "description": ""
      },
      {
        "id": "height()",
        "name": "height",
        "signature": "int height()",
        "description": ""
      },
      {
        "id": "fill(int,int,int,int,int)",
        "name": "fill",
        "signature": "void fill(int x, int y, int width, int height, int argb)",
        "description": ""
      },
      {
        "id": "roundedRect(int,int,int,int,int,int)",
        "name": "roundedRect",
        "signature": "void roundedRect(int x, int y, int width, int height, int radius, int argb)",
        "description": ""
      },
      {
        "id": "text(java.lang.String,int,int,int)",
        "name": "text",
        "signature": "void text(String text, int x, int y, int argb)",
        "description": ""
      },
      {
        "id": "textWidth(java.lang.String)",
        "name": "textWidth",
        "signature": "int textWidth(String text)",
        "description": ""
      },
      {
        "id": "item(dev.agility.api.ItemView,int,int)",
        "name": "item",
        "signature": "default void item(ItemView item, int x, int y)",
        "description": ""
      },
      {
        "id": "picture(dev.agility.api.ui.Picture,int,int,int,int)",
        "name": "picture",
        "signature": "default void picture(Picture picture, int x, int y, int width, int height)",
        "description": ""
      },
      {
        "id": "picture(dev.agility.api.ui.Picture,int,int,int,int,int,int,int,int)",
        "name": "picture",
        "signature": "default void picture(Picture picture, int x, int y, int width, int height, int sourceX, int sourceY, int sourceWidth, int sourceHeight)",
        "description": ""
      },
      {
        "id": "centeredText(java.lang.String,int,int,int)",
        "name": "centeredText",
        "signature": "default void centeredText(String text, int centerX, int y, int argb)",
        "description": ""
      },
      {
        "id": "scale()",
        "name": "scale",
        "signature": "default float scale()",
        "description": ""
      },
      {
        "id": "rect(float,float,float,float,float,int)",
        "name": "rect",
        "signature": "default void rect(float x, float y, float width, float height, float radius, int argb)",
        "description": ""
      },
      {
        "id": "rect(float,float,float,float,float,float,float,float,int)",
        "name": "rect",
        "signature": "default void rect(float x, float y, float width, float height, float topLeft, float topRight, float bottomRight, float bottomLeft, int argb)",
        "description": ""
      },
      {
        "id": "outline(float,float,float,float,float,float,int)",
        "name": "outline",
        "signature": "default void outline(float x, float y, float width, float height, float radius, float thickness, int argb)",
        "description": ""
      },
      {
        "id": "circle(float,float,float,int)",
        "name": "circle",
        "signature": "default void circle(float centerX, float centerY, float radius, int argb)",
        "description": ""
      },
      {
        "id": "shadow(float,float,float,float,float,float,int)",
        "name": "shadow",
        "signature": "default void shadow(float x, float y, float width, float height, float radius, float blur, int argb)",
        "description": ""
      },
      {
        "id": "text(dev.agility.api.ui.Font,java.lang.String,float,float,int)",
        "name": "text",
        "signature": "default void text(Font font, String text, float x, float y, int argb)",
        "description": ""
      },
      {
        "id": "centeredText(dev.agility.api.ui.Font,java.lang.String,float,float,int)",
        "name": "centeredText",
        "signature": "default void centeredText(Font font, String text, float centerX, float y, int argb)",
        "description": ""
      },
      {
        "id": "picture(dev.agility.api.ui.Picture,float,float,float,float)",
        "name": "picture",
        "signature": "default void picture(Picture picture, float x, float y, float width, float height)",
        "description": ""
      },
      {
        "id": "push()",
        "name": "push",
        "signature": "default void push()",
        "description": ""
      },
      {
        "id": "pop()",
        "name": "pop",
        "signature": "default void pop()",
        "description": ""
      },
      {
        "id": "translate(float,float)",
        "name": "translate",
        "signature": "default void translate(float x, float y)",
        "description": ""
      },
      {
        "id": "opacity(float)",
        "name": "opacity",
        "signature": "default void opacity(float alpha)",
        "description": ""
      },
      {
        "id": "clip(float,float,float,float)",
        "name": "clip",
        "signature": "default void clip(float x, float y, float width, float height)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ui/Canvas.java",
    "reference": "../../build/docs/api/dev/agility/api/ui/Canvas.html"
  },
  {
    "name": "ClientScreen",
    "qualified": "dev.agility.api.ui.ClientScreen",
    "package": "dev.agility.api.ui",
    "group": "UI",
    "kind": "interface",
    "declaration": "public interface ClientScreen",
    "description": "",
    "members": [
      {
        "id": "title()",
        "name": "title",
        "signature": "String title()",
        "description": ""
      },
      {
        "id": "render(dev.agility.api.ui.Canvas,int,int,float)",
        "name": "render",
        "signature": "void render(Canvas canvas, int mouseX, int mouseY, float delta)",
        "description": ""
      },
      {
        "id": "mouseClicked(double,double,int)",
        "name": "mouseClicked",
        "signature": "default boolean mouseClicked(double x, double y, int button)",
        "description": ""
      },
      {
        "id": "mouseDragged(double,double,int,double,double)",
        "name": "mouseDragged",
        "signature": "default boolean mouseDragged(double x, double y, int button, double deltaX, double deltaY)",
        "description": ""
      },
      {
        "id": "mouseReleased(double,double,int)",
        "name": "mouseReleased",
        "signature": "default boolean mouseReleased(double x, double y, int button)",
        "description": ""
      },
      {
        "id": "keyPressed(int,int,int)",
        "name": "keyPressed",
        "signature": "default boolean keyPressed(int key, int scancode, int modifiers)",
        "description": ""
      },
      {
        "id": "mouseScrolled(double,double,double)",
        "name": "mouseScrolled",
        "signature": "default boolean mouseScrolled(double x, double y, double amount)",
        "description": ""
      },
      {
        "id": "charTyped(int)",
        "name": "charTyped",
        "signature": "default boolean charTyped(int codepoint)",
        "description": ""
      },
      {
        "id": "closed()",
        "name": "closed",
        "signature": "default void closed()",
        "description": ""
      },
      {
        "id": "layout(int,int)",
        "name": "layout",
        "signature": "default void layout(int width, int height)",
        "description": ""
      },
      {
        "id": "mouseMoved(double,double)",
        "name": "mouseMoved",
        "signature": "default void mouseMoved(double x, double y)",
        "description": ""
      },
      {
        "id": "keyReleased(int,int,int)",
        "name": "keyReleased",
        "signature": "default boolean keyReleased(int key, int scancode, int modifiers)",
        "description": ""
      },
      {
        "id": "pausesGame()",
        "name": "pausesGame",
        "signature": "default boolean pausesGame()",
        "description": ""
      },
      {
        "id": "closesOnEscape()",
        "name": "closesOnEscape",
        "signature": "default boolean closesOnEscape()",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ui/ClientScreen.java",
    "reference": "../../build/docs/api/dev/agility/api/ui/ClientScreen.html"
  },
  {
    "name": "Colors",
    "qualified": "dev.agility.api.ui.Colors",
    "package": "dev.agility.api.ui",
    "group": "UI",
    "kind": "class",
    "declaration": "public final class Colors extends Object",
    "description": "",
    "members": [
      {
        "id": "argb(int,int,int,int)",
        "name": "argb",
        "signature": "public static int argb(int alpha, int red, int green, int blue)",
        "description": ""
      },
      {
        "id": "alpha(int)",
        "name": "alpha",
        "signature": "public static int alpha(int argb)",
        "description": ""
      },
      {
        "id": "withAlpha(int,float)",
        "name": "withAlpha",
        "signature": "public static int withAlpha(int argb, float alpha)",
        "description": ""
      },
      {
        "id": "fade(int,float)",
        "name": "fade",
        "signature": "public static int fade(int argb, float factor)",
        "description": ""
      },
      {
        "id": "mix(int,int,float)",
        "name": "mix",
        "signature": "public static int mix(int from, int to, float t)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ui/Colors.java",
    "reference": "../../build/docs/api/dev/agility/api/ui/Colors.html"
  },
  {
    "name": "Easing",
    "qualified": "dev.agility.api.ui.Easing",
    "package": "dev.agility.api.ui",
    "group": "UI",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface Easing",
    "description": "",
    "members": [
      {
        "id": "LINEAR",
        "name": "LINEAR",
        "signature": "static final Easing LINEAR",
        "description": ""
      },
      {
        "id": "OUT_QUAD",
        "name": "OUT_QUAD",
        "signature": "static final Easing OUT_QUAD",
        "description": ""
      },
      {
        "id": "OUT_CUBIC",
        "name": "OUT_CUBIC",
        "signature": "static final Easing OUT_CUBIC",
        "description": ""
      },
      {
        "id": "OUT_QUINT",
        "name": "OUT_QUINT",
        "signature": "static final Easing OUT_QUINT",
        "description": ""
      },
      {
        "id": "OUT_EXPO",
        "name": "OUT_EXPO",
        "signature": "static final Easing OUT_EXPO",
        "description": ""
      },
      {
        "id": "IN_OUT_CUBIC",
        "name": "IN_OUT_CUBIC",
        "signature": "static final Easing IN_OUT_CUBIC",
        "description": ""
      },
      {
        "id": "OUT_BACK",
        "name": "OUT_BACK",
        "signature": "static final Easing OUT_BACK",
        "description": ""
      },
      {
        "id": "apply(float)",
        "name": "apply",
        "signature": "float apply(float t)",
        "description": ""
      },
      {
        "id": "cubicBezier(float,float,float,float)",
        "name": "cubicBezier",
        "signature": "static Easing cubicBezier(float x1, float y1, float x2, float y2)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ui/Easing.java",
    "reference": "../../build/docs/api/dev/agility/api/ui/Easing.html"
  },
  {
    "name": "Font",
    "qualified": "dev.agility.api.ui.Font",
    "package": "dev.agility.api.ui",
    "group": "UI",
    "kind": "interface",
    "declaration": "public interface Font",
    "description": "",
    "members": [
      {
        "id": "size()",
        "name": "size",
        "signature": "float size()",
        "description": ""
      },
      {
        "id": "width(java.lang.String)",
        "name": "width",
        "signature": "float width(String text)",
        "description": ""
      },
      {
        "id": "ascent()",
        "name": "ascent",
        "signature": "float ascent()",
        "description": ""
      },
      {
        "id": "lineHeight()",
        "name": "lineHeight",
        "signature": "float lineHeight()",
        "description": ""
      },
      {
        "id": "fit(java.lang.String,float)",
        "name": "fit",
        "signature": "int fit(String text, float maxWidth)",
        "description": ""
      },
      {
        "id": "sized(float)",
        "name": "sized",
        "signature": "Font sized(float size)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ui/Font.java",
    "reference": "../../build/docs/api/dev/agility/api/ui/Font.html"
  },
  {
    "name": "Font.Weight",
    "qualified": "dev.agility.api.ui.Font.Weight",
    "package": "dev.agility.api.ui",
    "group": "UI",
    "kind": "enum",
    "declaration": "public static enum Font.Weight extends Enum<Font.Weight>",
    "description": "",
    "members": [
      {
        "id": "REGULAR",
        "name": "REGULAR",
        "signature": "public static final Font.Weight REGULAR",
        "description": ""
      },
      {
        "id": "MEDIUM",
        "name": "MEDIUM",
        "signature": "public static final Font.Weight MEDIUM",
        "description": ""
      },
      {
        "id": "SEMIBOLD",
        "name": "SEMIBOLD",
        "signature": "public static final Font.Weight SEMIBOLD",
        "description": ""
      },
      {
        "id": "BOLD",
        "name": "BOLD",
        "signature": "public static final Font.Weight BOLD",
        "description": ""
      },
      {
        "id": "values()",
        "name": "values",
        "signature": "public static Font.Weight[] values()",
        "description": "Returns an array containing the constants of this enum class, in the order they are declared."
      },
      {
        "id": "valueOf(java.lang.String)",
        "name": "valueOf",
        "signature": "public static Font.Weight valueOf(String name)",
        "description": "Returns the enum constant of this class with the specified name. The string must match exactly an identifier used to declare an enum constant in this class. (Extraneous whitespace characters are not permitted.)"
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ui/Font.java",
    "reference": "../../build/docs/api/dev/agility/api/ui/Font.Weight.html"
  },
  {
    "name": "HudCallback",
    "qualified": "dev.agility.api.ui.HudCallback",
    "package": "dev.agility.api.ui",
    "group": "UI",
    "kind": "interface",
    "declaration": "@FunctionalInterface public interface HudCallback",
    "description": "",
    "members": [
      {
        "id": "render(dev.agility.api.ui.Canvas)",
        "name": "render",
        "signature": "void render(Canvas canvas) throws Exception",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ui/HudCallback.java",
    "reference": "../../build/docs/api/dev/agility/api/ui/HudCallback.html"
  },
  {
    "name": "Picture",
    "qualified": "dev.agility.api.ui.Picture",
    "package": "dev.agility.api.ui",
    "group": "UI",
    "kind": "interface",
    "declaration": "public interface Picture extends AutoCloseable",
    "description": "",
    "members": [
      {
        "id": "width()",
        "name": "width",
        "signature": "int width()",
        "description": ""
      },
      {
        "id": "height()",
        "name": "height",
        "signature": "int height()",
        "description": ""
      },
      {
        "id": "update(dev.agility.api.ui.Bitmap)",
        "name": "update",
        "signature": "void update(Bitmap bitmap)",
        "description": ""
      },
      {
        "id": "close()",
        "name": "close",
        "signature": "void close()",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ui/Picture.java",
    "reference": "../../build/docs/api/dev/agility/api/ui/Picture.html"
  },
  {
    "name": "Spring",
    "qualified": "dev.agility.api.ui.Spring",
    "package": "dev.agility.api.ui",
    "group": "UI",
    "kind": "class",
    "declaration": "public final class Spring extends Object",
    "description": "",
    "members": [
      {
        "id": "<init>(float)",
        "name": "Spring",
        "signature": "public Spring(float value)",
        "description": ""
      },
      {
        "id": "stiffness(float)",
        "name": "stiffness",
        "signature": "public Spring stiffness(float stiffness)",
        "description": ""
      },
      {
        "id": "damping(float)",
        "name": "damping",
        "signature": "public Spring damping(float damping)",
        "description": ""
      },
      {
        "id": "to(float)",
        "name": "to",
        "signature": "public Spring to(float target)",
        "description": ""
      },
      {
        "id": "snap(float)",
        "name": "snap",
        "signature": "public Spring snap(float value)",
        "description": ""
      },
      {
        "id": "target()",
        "name": "target",
        "signature": "public float target()",
        "description": ""
      },
      {
        "id": "velocity()",
        "name": "velocity",
        "signature": "public float velocity()",
        "description": ""
      },
      {
        "id": "settled()",
        "name": "settled",
        "signature": "public boolean settled()",
        "description": ""
      },
      {
        "id": "value()",
        "name": "value",
        "signature": "public float value()",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ui/Spring.java",
    "reference": "../../build/docs/api/dev/agility/api/ui/Spring.html"
  },
  {
    "name": "Ui",
    "qualified": "dev.agility.api.ui.Ui",
    "package": "dev.agility.api.ui",
    "group": "UI",
    "kind": "class",
    "declaration": "public final class Ui extends Object",
    "description": "",
    "members": [
      {
        "id": "TEXT",
        "name": "TEXT",
        "signature": "public static final int TEXT",
        "description": ""
      },
      {
        "id": "MUTED",
        "name": "MUTED",
        "signature": "public static final int MUTED",
        "description": ""
      },
      {
        "id": "PANEL",
        "name": "PANEL",
        "signature": "public static final int PANEL",
        "description": ""
      },
      {
        "id": "SURFACE",
        "name": "SURFACE",
        "signature": "public static final int SURFACE",
        "description": ""
      },
      {
        "id": "HOVER",
        "name": "HOVER",
        "signature": "public static final int HOVER",
        "description": ""
      },
      {
        "id": "contains(double,double,int,int,int,int)",
        "name": "contains",
        "signature": "public static boolean contains(double mouseX, double mouseY, int x, int y, int width, int height)",
        "description": ""
      },
      {
        "id": "contains(double,double,float,float,float,float)",
        "name": "contains",
        "signature": "public static boolean contains(double mouseX, double mouseY, float x, float y, float width, float height)",
        "description": ""
      },
      {
        "id": "button(dev.agility.api.ui.Canvas,java.lang.String,int,int,int,int,boolean)",
        "name": "button",
        "signature": "public static void button(Canvas canvas, String text, int x, int y, int width, int height, boolean hovered)",
        "description": ""
      },
      {
        "id": "button(dev.agility.api.ui.Canvas,dev.agility.api.ui.Font,java.lang.String,float,float,float,float,float)",
        "name": "button",
        "signature": "public static void button(Canvas canvas, Font font, String text, float x, float y, float width, float height, float hover)",
        "description": ""
      },
      {
        "id": "toggle(dev.agility.api.ui.Canvas,int,int,boolean)",
        "name": "toggle",
        "signature": "public static void toggle(Canvas canvas, int x, int y, boolean on)",
        "description": ""
      },
      {
        "id": "toggle(dev.agility.api.ui.Canvas,float,float,float)",
        "name": "toggle",
        "signature": "public static void toggle(Canvas canvas, float x, float y, float progress)",
        "description": ""
      }
    ],
    "source": "../../api/src/main/java/dev/agility/api/ui/Ui.java",
    "reference": "../../build/docs/api/dev/agility/api/ui/Ui.html"
  }
];
