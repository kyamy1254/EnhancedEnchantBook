"""Isolated real-server matrix. Preparation never accepts the Minecraft EULA."""
import argparse, hashlib, json, os, shutil, subprocess, sys, threading, time, urllib.request
from pathlib import Path

HERE = Path(__file__).resolve().parent
parser = argparse.ArgumentParser()
parser.add_argument('--java', default='java')
parser.add_argument('--work-dir', type=Path, default=HERE/'runs')
parser.add_argument('--prepare-only', action='store_true')
parser.add_argument('--accept-eula', action='store_true', help='Use ONLY after the operator has accepted https://aka.ms/MinecraftEULA')
parser.add_argument('--case', choices=['paper-26.1.2','paper-26.2','paper-26.3','paper-26.4.1','purpur-26.1.2','purpur-26.2','purpur-26.3','purpur-26.4.1'])
args=parser.parse_args()
root=args.work_dir.resolve()
if root.exists() and any(root.iterdir()) and not (root/'.eeb-integration-root').exists():
    parser.error('Existing directory is not marked as an EEB test workspace; choose an empty dedicated directory.')
root.mkdir(parents=True, exist_ok=True)
(root/'.eeb-integration-root').write_text('EnhancedEnchantBook integration tests\n', encoding='utf-8')
servers=json.loads((HERE/'servers.json').read_text(encoding='utf-8'))
if args.case: servers=[s for s in servers if s['software']+'-'+s['version']==args.case]

def download(server):
    filename=f"{server['software']}-{server['version']}-{server['build']}.jar"
    dest=root/'downloads'/filename
    dest.parent.mkdir(exist_ok=True)
    algo='sha256' if 'sha256' in server else 'md5'
    def valid(): return dest.exists() and hashlib.new(algo,dest.read_bytes()).hexdigest()==server[algo]
    if not valid():
        print('Downloading '+filename, flush=True)
        request=urllib.request.Request(server['url'], headers={'User-Agent':'EnhancedEnchantBook-Integration/1.5.1 (+https://papermc.io)'})
        with urllib.request.urlopen(request,timeout=120) as response, dest.open('wb') as file:
            shutil.copyfileobj(response,file)
        if not valid(): raise RuntimeError('Server checksum mismatch: '+filename)
    return dest

archives={s['software']+'-'+s['version']:download(s) for s in servers}
if args.prepare_only:
    print('Preparation complete; no servers started and no EULA accepted.',flush=True)
    sys.exit(0)
if not args.accept_eula: parser.error('Server execution requires the operator to accept the Minecraft EULA and pass --accept-eula.')
plugin=HERE.parent/'target/EnhancedEnchantBook-1.5.1.jar'
harness=HERE/'harness/target/EEBIntegration-1.5.1.jar'
if not plugin.exists() or not harness.exists(): parser.error('Build the main plugin and integration/harness first.')

def run_server(folder, version, port, attempt):
    env=os.environ.copy(); env['EEB_TEST_RESTART']=str(attempt)
    process=subprocess.Popen([args.java,'-Xms256M','-Xmx1G','-XX:ActiveProcessorCount=2','-jar','server.jar','--nogui'],cwd=folder,
                             stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,encoding='utf-8',errors='replace',env=env,
                             creationflags=getattr(subprocess,'CREATE_NO_WINDOW',0))
    ready=threading.Event(); done=threading.Event(); failures=[]; passed=[]; completed=[]
    def output():
        with (folder/f'run-{attempt}.log').open('w',encoding='utf-8') as file:
            for line in process.stdout:
                file.write(line); file.flush()
                if 'EEB_TEST_READY' in line: ready.set()
                if 'EEB_TEST_PASS:' in line: passed.append(line.strip())
                if 'EEB_TEST_FAIL' in line: failures.append(line.strip()); done.set()
                if 'EEB_TEST_COMPLETE' in line: completed.append(True); done.set()
        done.set()
    reader=threading.Thread(target=output,daemon=True); reader.start()
    try:
        deadline=time.monotonic()+300
        while not ready.wait(1):
            if process.poll() is not None or time.monotonic()>deadline: raise RuntimeError('Server did not become ready; inspect '+str(folder/f'run-{attempt}.log'))
        if not done.wait(180): raise RuntimeError('Gameplay test timeout')
        if failures: raise RuntimeError('; '.join(failures))
        actual={line.split('EEB_TEST_PASS:',1)[1].strip() for line in passed}
        expected=set(REQUIRED_SCENARIOS)
        if attempt: expected.update(['restart-preserves-current-native-book-and-equipment', 'restart-restores-unloaded-frozen-water-journal'])
        missing=expected-actual
        if not completed or missing: raise RuntimeError('Missing required scenarios: '+', '.join(sorted(missing)))
        return {'passes':passed,'log':str(folder/f'run-{attempt}.log')}
    finally:
        if process.poll() is None:
            try: process.stdin.write('stop\n'); process.stdin.flush(); process.wait(timeout=45)
            except (OSError,subprocess.TimeoutExpired): process.terminate(); process.wait(timeout=15)
        reader.join(timeout=5)

REQUIRED_SCENARIOS = ['enchanting-reinsert-switch-and-reopen-stable-seed-prices', 'anvil-native-custom-fee-once-and-repeat-cost-stable', 'anvil-plain-book-deferred-cost-and-prior-work', 'anvil-overlevel-delta-and-native-rename-cost', 'anvil-stale-update-and-native-repair-item-count', 'block-collection-final-cancel-edit-spawn-owner-and-full-inventory', 'replant-ground-seed-owner-and-pickup-permissions', 'rapid-arrow-denied-hit-restores-same-tick-hurt-state', 'homing-canceled-collision-retains-guidance', 'all-special-shot-enchants-preserve-fireworks', 'anti-venom-external-plugin-effects-shortened-once', 'anti-venom-infinite-duration-preserved', 'anvil-rejects-stacked-plain-books-preserves-input', 'area-experience-events', 'area-protection-smelting-telepathy', 'area-telepathy-one-pickup-sound', 'bomb-compact-vanilla-particles-without-smoke-jets', 'bomb-native-self-damage', 'canceled-origin-no-area-side-effects', 'canceled-player-death-preserves-original-soulbound', 'catalog-close-cancels-queued-navigation', 'catalog-deferred-navigation-latest-click-wins', 'commands-admin-only-root-and-give-level-completion', 'commands-console-context-and-invalid-level-no-mutation', 'commands-general-admin-permissions-and-deep-completion', 'commands-individual-user-permission-denials', 'crossbow-burst-rocket-firing-sounds', 'crossbow-multishot-one-ammo', 'crossbow-original-weapon-only', 'current-native-book-and-equipment-level-lifecycle', 'death-early-late-cancel-and-successful-rewards', 'death-final-drop-edits-and-removal-respected', 'death-full-inventory-returns-reserved-loot', 'deflection-shooter-aim-gravity-and-timed-cleanup', 'effect-arrow-native-collision-and-original-ammo-pickup', 'enchanting-preview-equals-result', 'equipment-and-external-potion-ownership', 'felling-movement-cancellation', 'felling-natural-tree-success', 'felling-protects-log-buildings', 'felling-tool-switch-cancellation', 'firework-burst-retains-original-rocket-metadata', 'frozen-denied-restoration-keeps-journal-and-retries', 'frozen-flight-water-and-protection', 'frozen-journal-unload-reload-preserves-flowing-water', 'frozen-restart-reservation-saved-in-unloaded-chunk', 'frozen-temporary-water-restoration', 'grindstone-native-result-has-no-hidden-effects', 'harpoon-air-water-gravity-and-retained-speed', 'harpoon-bow-charge-and-fixed-crossbow-speed', 'harpoon-grounded-expiry-cleans-up-model', 'harpoon-native-ground-collision-model-and-no-pickup', 'harpoon-power-damage-matches-native-arrow', 'harpoon-real-trident-and-arrow-damage', 'harpoon-skipped-tipped-ammo-keeps-instant-healing', 'harpoon-skips-spectral-ammo-and-preserves-glowing', 'harpoon-skips-tipped-ammo-and-preserves-native-effects', 'harpoon-special-ammo-burst-preserves-duration-component', 'harpoon-special-ammo-canceled-hit-has-no-effects', 'held-crossbow-reloads-without-firing', 'homing-charge-three-stage-private-glow', 'homing-complete-retains-target-outside-acquisition-cone', 'homing-damage-three-quarters-of-native-arrow', 'homing-guidance-keeps-gravity-and-moves-toward-target', 'homing-private-red-team-restores-real-team', 'leaping-boots-only-and-unsupported-leggings-inactive', 'loaded-crossbow-ammo-independent-of-current-offhand', 'master-librarian-trade', 'mowing-native-player-break-and-effects', 'native-item-world-storage', 'native-removal-ignores-stale-persistent-level', 'offhand-effect-arrow-priority', 'offhand-firework-priority-and-metadata', 'range-harvest-and-replant-together', 'range-harvest-zero-hardness-durability', 'rapid-arrows-bypass-native-hurt-cooldown', 'rapid-firework-native-damage-protection-and-scoped-hurt-state', 'rapid-starless-firework-keeps-hurt-state', 'replant-consumes-one-seed', 'replant-does-not-overwrite', 'replant-placement-protection', 'soulbound-equipment-only-death-event-and-consumption', 'soulbound-full-inventory-and-armor-consumption-after-final-death', 'special-effect-arrow-keeps-native-potion', 'startup-current-native-enchantments-and-26-books', 'testkit-leaping-on-boots-only', 'testkit-native-function-and-firework-components', 'testkit-twenty-two-nonconflicting-weapons', 'trajectory-charged-bow-private-particles', 'trajectory-firework-loaded-crossbow-skips-preview', 'trajectory-near-clip-and-highlighted-wall-impact', 'burst-rocket-exact-ammo-and-native-durability-budget', 'master-librarian-rarity-price-discounts-and-existing-trade', 'balance-arrow-rocket-pve-pvp-composed-damage', 'antigravity-fall-only-preserves-mace-distance', 'fishing-reward-only-replaces-native-treasure', 'thorn-blocked-damage-and-late-cancel', 'thorn-timed-mace-overhead-parry-cooldown-and-rear', 'burst-multishot-shared-budget-offhand-cancel-and-switch', 'table-power-gates-preview-result-and-hidden-additions', 'table-probability-change-rejects-stale-preview']

results=[]
try:
    for i,server in enumerate(servers):
        name=server['software']+'-'+server['version']; folder=root/name
        folder.mkdir(exist_ok=True); (folder/'plugins').mkdir(exist_ok=True)
        shutil.copy2(archives[name],folder/'server.jar'); shutil.copy2(plugin,folder/'plugins'/plugin.name); shutil.copy2(harness,folder/'plugins'/harness.name)
        (folder/'eula.txt').write_text('eula=true\n',encoding='utf-8')
        port=25580+i
        (folder/'server.properties').write_text(f'server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nenforce-secure-profile=false\nspawn-protection=0\nview-distance=2\nsimulation-distance=2\nlevel-type=minecraft:flat\ngenerator-settings={{"layers":[{{"block":"minecraft:bedrock","height":1}},{{"block":"minecraft:stone","height":2}}],"biome":"minecraft:plains","features":false,"lakes":false,"structure_overrides":[]}}\ngenerate-structures=false\nallow-nether=false\nmax-players=2\n',encoding='utf-8')
        record={'software':server['software'],'version':server['version'],'build':server['build'],'runs':[], 'status':'running'}
        results.append(record)
        for attempt in range(2):
            print(f'Testing {name} ({"first boot" if attempt==0 else "restart"})',flush=True)
            try: record['runs'].append(run_server(folder,server['version'],port,attempt))
            except Exception as error:
                record['status']='failed';record['error']=str(error);raise
        record['status']='passed'
        print(name+' passed',flush=True)
finally:
    (root/'results.json').write_text(json.dumps(results,ensure_ascii=False,indent=2),encoding='utf-8')
