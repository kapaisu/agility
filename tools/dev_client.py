#!/usr/bin/env python3
"""Run or debug a remapped native mod in its own development instance."""
import argparse
from dataclasses import replace
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import time

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
from tools.game_runtime import Installation, LaunchError, Settings, cache_roots, default_java, read_mod


def prepare_plan(state, mod, java, debug=False, debug_port=5005, suspend=True, progress=lambda *args: None, minecraft=None):
    if debug and (type(debug_port) is not int or not 1024 <= debug_port <= 65535):
        raise LaunchError("debug-port must be between 1024 and 65535")
    mod = Path(mod).resolve()
    if not mod.is_file() or not mod.name.endswith('.jar'):
        raise LaunchError("Build a remapped native mod JAR before running the development client")
    read_mod(mod)
    installation = Installation(state, sources=[ROOT/'.deps/game/cache', *cache_roots()])
    if minecraft:
        installation.version = minecraft
    if installation.running_pid() is not None:
        raise LaunchError("The development instance is already running")
    manifest = installation.prepare(progress)
    with tempfile.TemporaryDirectory(prefix='agility-dev-mod-') as temporary:
        copy = Path(temporary)/'agility-development.jar'
        shutil.copyfile(mod, copy)
        installed = installation.install_bundled_mod(copy)
    if installed.name.endswith('.disabled'):
        raise LaunchError("The development mod is disabled in this instance; enable it before running")
    settings = replace(Settings.load(installation.state), java=str(java), agility=True)
    plan = installation.plan(settings, manifest)
    if debug:
        mode = 'y' if suspend else 'n'
        plan.arguments.insert(0, f'-agentlib:jdwp=transport=dt_socket,server=y,suspend={mode},address=127.0.0.1:{debug_port}')
    return installation, plan


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--state-dir', type=Path, required=True)
    parser.add_argument('--mod', type=Path, required=True)
    parser.add_argument('--java', default=default_java())
    parser.add_argument('--minecraft', default=None, help='Minecraft version for the development instance')
    parser.add_argument('--debug', action='store_true')
    parser.add_argument('--debug-port', type=int, default=5005)
    parser.add_argument('--suspend', action=argparse.BooleanOptionalAction, default=True)
    parser.add_argument('--print-command', action='store_true', help='Prepare/validate and print JSON without launching Minecraft')
    args = parser.parse_args()
    last = [0.0]
    def progress(done, total, message):
        if time.monotonic()-last[0] >= 1 or done == total:
            print(message, file=sys.stderr, flush=True)
            last[0] = time.monotonic()
    installation, plan = prepare_plan(args.state_dir, args.mod, args.java, args.debug, args.debug_port, args.suspend, progress, args.minecraft)
    if args.print_command:
        print(json.dumps({'program':plan.program,'arguments':plan.arguments,'workingDirectory':str(plan.game_dir)}, indent=2))
        return 0
    if args.debug:
        print(f'Debugger: 127.0.0.1:{args.debug_port}; suspend={args.suspend}', flush=True)
    process = installation.spawn_game(plan, sys.stdout)
    try:
        return process.wait()
    except KeyboardInterrupt:
        if process.poll() is None:
            process.terminate()
            try:
                process.wait(timeout=5)
            except subprocess.TimeoutExpired:
                process.kill(); process.wait(timeout=5)
        return 130
    finally:
        installation.clear_running(process.pid)


if __name__ == '__main__':
    try:
        sys.exit(main())
    except (LaunchError, OSError, ValueError) as error:
        print(f'Agility development client: {error}', file=sys.stderr)
        sys.exit(1)
