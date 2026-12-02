#!/usr/bin/env python3
"""Check the public API against a committed Java descriptor/signature baseline."""
import argparse
import json
from pathlib import Path
import subprocess
import zipfile
from project import VERSION

ROOT = Path(__file__).resolve().parents[1]


def surface(jar, javap):
    with zipfile.ZipFile(jar) as archive:
        names = sorted(name[:-6].replace('/', '.') for name in archive.namelist()
                       if name.startswith('dev/agility/api/') and name.endswith('.class') and not name.endswith('package-info.class'))
    result = {}
    # One javap invocation keeps this check practical as the API grows.
    output = subprocess.run([str(javap), '-classpath', str(jar), '-public', '-constants', '-s', *names],
                            check=True, capture_output=True, text=True).stdout
    current = None
    declaration = None
    for line in output.splitlines():
        text = line.strip()
        if text.endswith('{'):
            declaration = None
            if text.startswith(('public ', 'protected ')):
                import re
                name = re.search(r'\b(?:class|interface|enum)\s+([^\s<{]+)', text).group(1)
                current = result[name] = {'declaration': text, 'members': {}}
            else:
                current = None
        elif text == '}':
            current = None
        elif current is not None and text.startswith('descriptor:'):
            descriptor = text.partition(':')[2].strip()
            name = declaration.partition('(')[0].split()[-1] if '(' in declaration else declaration.partition('=')[0].rstrip('; ').split()[-1]
            current['members'][name + descriptor] = declaration
        elif current is not None and text.endswith(';'):
            declaration = text
    return result


def differences(baseline, current):
    errors = []
    for name, previous in baseline.items():
        now = current.get(name)
        if now is None:
            errors.append(f'Removed public type: {name}')
            continue
        if previous['declaration'] != now['declaration']:
            errors.append(f'Changed public type declaration: {name}')
        for member, declaration in previous['members'].items():
            if now['members'].get(member) != declaration:
                errors.append(f'Removed/changed member: {name}.{member}')
        for member, declaration in now['members'].items():
            if member not in previous['members'] and ' abstract ' in declaration:
                errors.append(f'Added abstract obligation: {name}.{member}')
    return errors


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--jar', type=Path, default=ROOT/f'api/build/libs/agility-api-{VERSION}.jar')
    parser.add_argument('--baseline', type=Path, default=ROOT/'api/compatibility/api-1.json')
    parser.add_argument('--javap', default='javap')
    parser.add_argument('--record', action='store_true', help='Explicitly create a baseline; never used by normal builds')
    args = parser.parse_args()
    current = surface(args.jar, args.javap)
    if not current:
        parser.error('No public Agility API types found')
    if args.record:
        if args.baseline.exists():
            parser.error('Refusing to overwrite an existing compatibility baseline')
        args.baseline.parent.mkdir(parents=True, exist_ok=True)
        args.baseline.write_text(json.dumps({'schema':1,'contract':1,'types':current},indent=2)+'\n')
        print(f'Recorded {len(current)} public API types in {args.baseline}')
        return
    errors = differences(json.loads(args.baseline.read_text())['types'], current)
    if errors:
        for error in errors:
            print(error)
        raise SystemExit(1)
    print(f'API contract 1 compatibility passed ({len(current)} public types).')


if __name__ == '__main__':
    main()
