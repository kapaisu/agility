import importlib.util
import json
from pathlib import Path
import sys
import subprocess
import tempfile
import unittest

spec = importlib.util.spec_from_file_location('compare_loaders', Path(__file__).with_name('compare_loaders.py'))
benchmark = importlib.util.module_from_spec(spec)
spec.loader.exec_module(benchmark)


class BenchmarkTest(unittest.TestCase):
    @unittest.skipUnless(Path('/usr/lib/jvm/java-21-openjdk/bin/java').is_file(), 'JDK 21 required')
    def test_packaged_java_probe_emits_one_readiness_marker_and_preserves_return_value(self):
        root = Path(__file__).resolve().parents[1]
        probe = root/'benchmark-agent/build/libs/agility-benchmark-agent-0.1.0.jar'
        if not probe.exists(): self.skipTest('Build the benchmark agent first')
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary)
            source = directory/'ProbeFixture.java'
            source.write_text('public class ProbeFixture {public static int ready(){return 42;} public static void main(String[] a){System.out.println("values="+ready()+","+ready());}}')
            subprocess.run(['/usr/lib/jvm/java-21-openjdk/bin/javac','--release','21',str(source)],check=True,capture_output=True)
            result = subprocess.run(['/usr/lib/jvm/java-21-openjdk/bin/java','-Xverify:all',f'-javaagent:{probe}',
                                     '-Dagility.benchmark.class=ProbeFixture','-Dagility.benchmark.method=ready',
                                     '-Dagility.benchmark.descriptor=()I','-cp',str(directory),'ProbeFixture'],
                                    capture_output=True,text=True,check=True)
            self.assertEqual(1,result.stdout.count(benchmark.MARKER))
            self.assertIn('values=42,42',result.stdout)
            payload = result.stdout.split(benchmark.MARKER,1)[1].splitlines()[0]
            self.assertGreater(json.loads(payload)['heapCommitted'],0)

    def test_measurement_requires_real_readiness_and_collects_memory(self):
        with tempfile.TemporaryDirectory() as temporary:
            # Explicit fixture output tests the harness, not Minecraft/Fabric performance.
            code = 'import time; print(\'[AGILITY_BENCH_READY] {"uptimeMillis":1,"heapUsed":42}\',flush=True); time.sleep(10)'
            plan = {'program':sys.executable,'arguments':['-c',code],'workingDirectory':temporary}
            result = benchmark.measure(plan, Path(temporary)/'client.log', timeout=2, settle=0.05)
            self.assertGreater(result['startupMillis'],0)
            self.assertEqual(42, result['probe']['heapUsed'])
            self.assertEqual(64,len(result['planSha256']))
            if sys.platform == 'linux': self.assertGreater(result['peakRssBytes'],0)

    def test_early_exit_and_timeout_are_failures_not_benchmark_results(self):
        with tempfile.TemporaryDirectory() as temporary:
            plan = {'program':sys.executable,'arguments':['-c','pass'],'workingDirectory':temporary}
            with self.assertRaisesRegex(RuntimeError,'exited before'):
                benchmark.measure(plan,Path(temporary)/'exit.log',timeout=2,settle=0)
            plan['arguments']=['-c','import time; time.sleep(10)']
            with self.assertRaisesRegex(RuntimeError,'never completed'):
                benchmark.measure(plan,Path(temporary)/'timeout.log',timeout=0.05,settle=0)

    @unittest.skipUnless(Path('/usr/lib/jvm/java-21-openjdk/bin/java').is_file(), 'JDK 21 required')
    def test_packaged_probe_collects_bounded_frame_intervals_after_warmup(self):
        root = Path(__file__).resolve().parents[1]
        probe = root/'benchmark-agent/build/libs/agility-benchmark-agent-0.1.0.jar'
        if not probe.exists(): self.skipTest('Build the benchmark agent first')
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary)
            source = directory/'FrameFixture.java'
            source.write_text('public class FrameFixture {public static long frame(){return 123L;} public static void main(String[] a){for(int i=0;i<12;i++){if(frame()!=123L)throw new AssertionError();}}}')
            subprocess.run(['/usr/lib/jvm/java-21-openjdk/bin/javac','--release','21',str(source)],check=True,capture_output=True)
            result = subprocess.run(['/usr/lib/jvm/java-21-openjdk/bin/java','-Xverify:all',f'-javaagent:{probe}',
                '-Dagility.benchmark.class=FrameFixture','-Dagility.benchmark.method=frame','-Dagility.benchmark.descriptor=()J',
                '-Dagility.benchmark.frames=3','-Dagility.benchmark.frameWarmup=2','-cp',str(directory),'FrameFixture'],
                capture_output=True,text=True,check=True)
            self.assertEqual(1,result.stdout.count(benchmark.MARKER))
            self.assertEqual(1,result.stdout.count(benchmark.FRAME_MARKER))
            payload=json.loads(result.stdout.split(benchmark.FRAME_MARKER,1)[1].splitlines()[0])
            self.assertEqual(3,payload['sampleCount']); self.assertEqual(2,payload['warmupFrames'])
            self.assertGreaterEqual(payload['p99Millis'],payload['medianMillis'])

    def test_harness_waits_for_requested_frames_instead_of_stopping_at_startup(self):
        with tempfile.TemporaryDirectory() as temporary:
            code = 'import time; print(\'[AGILITY_BENCH_READY] {"uptimeMillis":1}\',flush=True); time.sleep(0.1); print(\'[AGILITY_BENCH_FRAMES] {"sampleCount":3,"warmupFrames":2,"p95Millis":8.0}\',flush=True); time.sleep(10)'
            plan={'program':sys.executable,'arguments':['-c',code],'workingDirectory':temporary}
            result=benchmark.measure(plan,Path(temporary)/'frames.log',timeout=2,settle=0,frames=3,frame_warmup=2)
            self.assertEqual(8.0,result['titleFrameTimes']['p95Millis'])

    def test_missing_frame_marker_is_a_failure_even_after_ready(self):
        with tempfile.TemporaryDirectory() as temporary:
            code='import time; print(\'[AGILITY_BENCH_READY] {"uptimeMillis":1}\',flush=True); time.sleep(10)'
            plan={'program':sys.executable,'arguments':['-c',code],'workingDirectory':temporary}
            with self.assertRaisesRegex(RuntimeError,'never completed'):
                benchmark.measure(plan,Path(temporary)/'missing.log',timeout=0.15,settle=0,frames=3)
