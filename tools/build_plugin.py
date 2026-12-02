#!/usr/bin/env python3
"""Compile/package the Java Gradle plugin directly against a local Gradle 9.8 distribution."""
import argparse
import os
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import shutil
from build import ROOT, compile_module, package, run
from project import VERSION, source_digest


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--gradle-home', type=Path, default=os.environ.get('GRADLE_HOME'))
    parser.add_argument('--java-home', type=Path, default=os.environ.get('JAVA_HOME'))
    parser.add_argument('--smoke', action='store_true', help='Also apply/configure the plugin using Gradle ProjectBuilder')
    args = parser.parse_args()
    verification = ROOT / 'build/plugin-verification.json'
    verification.unlink(missing_ok=True)
    distribution = args.gradle_home
    if distribution is None and shutil.which('gradle'):
        distribution = Path(shutil.which('gradle')).resolve().parents[1]
        if not (distribution/'lib/gradle-core-api-9.8.0.jar').is_file():
            distribution = None
    if distribution is None:
        candidates = sorted((Path.home()/'.gradle/wrapper/dists/gradle-9.8.0-bin').glob('*/gradle-9.8.0'))
        distribution = candidates[0] if candidates else None
    if distribution is None or not (distribution/'lib/gradle-core-api-9.8.0.jar').is_file():
        parser.error('Pass --gradle-home pointing to an installed Gradle 9.8.0 distribution')
    suffix = '.exe' if os.name == 'nt' else ''
    java = args.java_home/f'bin/java{suffix}' if args.java_home else f'java{suffix}'
    javac = args.java_home/f'bin/javac{suffix}' if args.java_home else f'javac{suffix}'
    jars = [*sorted((distribution/'lib').glob('*.jar')), *sorted((distribution/'lib/plugins').glob('*.jar'))]
    # Kotlin DSL implementation jars are unnecessary for this Java API compilation; their
    # manifests can reference optional Kotlin distribution artifacts absent from the install.
    compile_classpath = [jar for jar in jars if 'kotlin' not in jar.name]
    classes = compile_module(javac,'gradle-plugin',classpath=compile_classpath)
    metadata = ROOT/'gradle-plugin/build/plugin-metadata/META-INF/gradle-plugins'
    metadata.mkdir(parents=True,exist_ok=True)
    (metadata/'dev.agility.mod.properties').write_text('implementation-class=dev.agility.gradle.AgilityPlugin\n')
    artifact = package('gradle-plugin','agility-gradle-plugin',classes,extra_dirs=[metadata.parents[1]])
    print(f'Compiled plugin: {artifact}',flush=True)
    if args.smoke:
        tests = compile_module(javac,'gradle-plugin','test',classpath=[classes,*compile_classpath])
        run(java,'--add-opens=java.base/java.lang=ALL-UNNAMED','-cp',os.pathsep.join(map(str,[classes,tests,*jars])),
            'dev.agility.gradle.PluginSmoke',ROOT)
    verification.write_text(json.dumps({
        'schema': 1, 'version': VERSION, 'sourceSha256': source_digest(),
        'artifactSha256': hashlib.sha256(artifact.read_bytes()).hexdigest(),
        'smokeExecuted': bool(args.smoke),
    }, indent=2) + '\n', encoding='utf-8')


if __name__ == '__main__':
    try:
        main()
    except subprocess.CalledProcessError as error:
        print(f'Plugin build/check failed (exit {error.returncode}); see the diagnostic above.',file=sys.stderr)
        sys.exit(1)
