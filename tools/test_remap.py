"""Execute remapped bytecode against a miniature obfuscated game, including inherited symbols."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[1]

def jdk_tool(name):
    executable = f"{name}.exe" if os.name == "nt" else name
    java_home = os.environ.get("JAVA_HOME")
    if java_home:
        candidate = Path(java_home) / "bin" / executable
        if candidate.is_file():
            return candidate
    located = shutil.which(name)
    return Path(located) if located else None


JAVA = jdk_tool("java")
JAVAC = jdk_tool("javac")

@unittest.skipUnless(
    JAVA is not None and JAVAC is not None
    and (ROOT / "build/game-tools/dev/agility/tools/RemapTool.class").is_file(),
    "Install a JDK and build the mapping tool first",
)
class RemapTest(unittest.TestCase):
    def test_jar_resources_inherited_members_aliases_and_descriptor_remapping(self):
        from build import dependency, ASM_VERSION, ASM_SHA256, ASM_COMMONS_SHA256
        asm = dependency('org.ow2.asm', 'asm', ASM_VERSION, ASM_SHA256)
        commons = dependency('org.ow2.asm', 'asm-commons', ASM_VERSION, ASM_COMMONS_SHA256)
        tools = os.pathsep.join(map(str, [ROOT/'build/game-tools', asm, commons]))
        def run(*args):
            result = subprocess.run(list(map(str,args)), capture_output=True, text=True)
            self.assertEqual(0, result.returncode, result.stderr)
            return result.stdout
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            official = root/'official'; official.mkdir()
            (root/'a.java').write_text('public class a { public int x=7; public String a(int v) {return "value"+v;} }')
            (root/'b.java').write_text('public class b extends a {}')
            run(JAVAC, '--release', '21', '-d', official, root/'a.java', root/'b.java')
            game = root/'game.jar'
            with zipfile.ZipFile(game,'w') as archive:
                for file in official.glob('*.class'): archive.write(file, file.name)
            mappings = root/'mappings.txt'
            mappings.write_text('named.Parent -> a:\n    int value -> x\n    java.lang.String compute(int) -> a\nnamed.Child -> b:\n')
            named = root/'named.jar'
            run(JAVA,'-cp',tools,'dev.agility.tools.RemapTool','named',mappings,game,game,named)
            source = root/'Mod.java'
            source.write_text('package sample; public class Mod { public String use(named.Child p){return p.compute(p.value);} }')
            classes = root/'classes'
            run(JAVAC,'--release','21','-cp',named,'-d',classes,source)
            mod = root/'mod-dev.jar'
            with zipfile.ZipFile(mod,'w') as archive:
                archive.write(classes/'sample/Mod.class','sample/Mod.class')
                archive.writestr('agility.targets.properties','call.owner=named.Child\ncall.name=compute\ncall.descriptor=(I)Ljava/lang/String;\nfield.owner=named.Child\nfield.name=value\nfield.descriptor=I\nfield.kind=field\n')
                archive.writestr('agility.mod.properties','id=test_mod\nnamespace=named\n')
                archive.writestr('assets/test.txt','preserved resource')
            runtime = root/'mod.jar'
            run(JAVA,'-cp',tools,'dev.agility.tools.RemapTool','official',mappings,game,mod,runtime)
            with zipfile.ZipFile(runtime) as archive:
                aliases = archive.read('agility.targets.properties').decode()
                self.assertIn('call.owner=b',aliases)
                self.assertIn('call.name=a',aliases)
                self.assertIn('field.name=x',aliases)
                self.assertIn('namespace=official',archive.read('agility.mod.properties').decode())
                self.assertEqual(b'preserved resource', archive.read('assets/test.txt'))
            again = root/'again.jar'
            run(JAVA,'-cp',tools,'dev.agility.tools.RemapTool','official',mappings,game,mod,again)
            self.assertEqual(runtime.read_bytes(), again.read_bytes())
            harness = root/'Harness.java'
            harness.write_text('public class Harness { public static void main(String[] args) throws Exception {Object mod=Class.forName("sample.Mod").getConstructor().newInstance(); System.out.println(mod.getClass().getMethod("use", b.class).invoke(mod,new b()));} }')
            run(JAVAC,'--release','21','-cp',game,'-d',official,harness)
            self.assertEqual('value7',run(JAVA,'-Xverify:all','-cp',os.pathsep.join(map(str,[official,runtime])),'Harness').strip())
