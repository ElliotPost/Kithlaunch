import sys, re, shutil, pathlib, json
here=pathlib.Path(__file__).parent; root=pathlib.Path(sys.argv[1])
for p in (root/'src').rglob('*'):
    if p.suffix not in ('.java','.json'): continue
    s=p.read_text(encoding='utf-8'); n=s
    n=re.sub(r'https://(api\.)?velo-client\.com','http://127.0.0.1:9',n)  # Velo's online services off
    n=re.sub(r'Velo Client(?! Contributors)','Kith Launcher',n).replace('VELO CLIENT','KITH LAUNCHER')
    def ren(t):  # whole word only: never part of a class name or path
        return re.sub(r'(?<![./$\w])Velo(?![\w$]| Client Contributors)','Kith',t)
    if p.suffix=='.java':  # only text inside quotes, so code names stay intact
        n=re.sub(r'"(?:\\.|[^"\\\n])*"',lambda m:ren(m.group()),n)
    elif '/lang/' in p.as_posix():
        n=ren(n)
    if n!=s: p.write_text(n,encoding='utf-8')
res=root/'src/client/resources'
mods=list(root.glob('src/*/resources/fabric.mod.json'))+list(root.glob('src/*/resources/velo-client*.mixins.json'))
for p in mods:  # use our panorama instead of Velo's title background
    s=p.read_text(); n=re.sub(r'"TitlePanoramaMixin"\s*,|,\s*"TitlePanoramaMixin"|"TitlePanoramaMixin"','',s)
    if n!=s: p.write_text(n)
for f in ['assets/velo-client/textures/icon/logo.png','assets/velo-client/icon.png']:
    for base in root.glob('src/*/resources'):
        if (base/f).exists(): shutil.copy(here/'assets/fox.png',base/f)
bg=res/'assets/minecraft/textures/gui/title/background'; bg.mkdir(parents=True,exist_ok=True)
for f in (here/'assets').glob('panorama_*'): shutil.copy(f,bg/f.name)
fm=root/'src/main/resources/fabric.mod.json'
if fm.exists():
    t=fm.read_text()
    t=re.sub(r'("description"\s*:\s*)"(?:\\.|[^"\\])*"',r'\1"Kith Launcher, based on Velo Client (MIT)."',t,count=1)
    fm.write_text(t)
for name,old,new in [('GlassTitle.java','font("VELO", "velo")','font("KITH", "velo")'),
                     ('VeloDrawerScreen.java','title(c, "VELO",','title(c, "KITH",')]:  # menu and ClickGUI wordmarks
    p=next(root.rglob(name)); t=p.read_text(encoding='utf-8')
    assert old in t, 'wordmark not found in '+name
    p.write_text(t.replace(old,new),encoding='utf-8')

C=root/'src/client/java/net/veloclient/velo/client'
def edit(rel,old,new,count=1):
    p=C/rel; t=p.read_text(encoding='utf-8')
    assert old in t, rel+': not found: '+old
    p.write_text(t.replace(old,new,count),encoding='utf-8')
def at_start(rel,head,code):  # insert code at the top of a method
    p=C/rel; t=p.read_text(encoding='utf-8')
    m=re.search(head+r'[^{;]*\{',t); assert m, rel+': no method '+head
    p.write_text(t[:m.end()]+'\n'+code+t[m.end():],encoding='utf-8')
for p in (root/'src').rglob('*'):  # our Discord
    if p.suffix in ('.java','.json'):
        t=p.read_text(encoding='utf-8')
        if 'tGwn8RsMpv' in t: p.write_text(t.replace('tGwn8RsMpv','7fsj3Ud2B'),encoding='utf-8')
# cosmetics free to use
at_start('network/StoreClient.java',r'public static boolean owns\(String itemId\)','if (true) return true;')
# friends: under construction
F='gui/FriendsScreen.java'
at_start(F,r'protected void layoutContent\(\)','if (true) return;')
at_start(F,r'protected void renderHeaderExtras\(','if (true) return;')
at_start(F,r'protected void renderContentLayer\(',"""if (true) {
    context.drawCenteredTextWithShadow(this.textRenderer, "Friends: under construction", contentX() + contentWidth() / 2, contentY() + 70, 0xFFF58220);
    return;
}""")
# no coins, no store
D='gui/drawer/VeloDrawerScreen.java'
edit(D,'{"store", "d_bag", "Store"}, ','')
edit(D,'"skins", "store", "*"','"skins", "*"')
P='gui/title/PauseMenu.java'
edit(P,'small.add(new Row(store, "Store", "store", null));','')
edit(P,'TitleKit.button(context, store, "Store", "store", false, false, mouseX, mouseY, false);',';')
edit(P,'place(store, playerX + 3, chipY, chipW, 20);','place(store, 0, 0, 0, 0);')
T='gui/title/TitleMenu.java'
edit(T,'"$store",','')
edit(T,'round.add(new Segment(storeRow, "Store", "bag"));',';')
edit(T,'boolean showStoreCard = look.store','boolean showStoreCard = false && look.store')
p=C/'social/VeloCommands.java'; t=p.read_text(encoding='utf-8')
t,n=re.subn(r'VeloChat\.info\("You have " \+ .*? Coins\."\)','VeloChat.info("Kith Launcher has no coins.")',t); assert n==1
p.write_text(t,encoding='utf-8')
# pack the wing, pet and emote models into the jar (Velo normally downloads them from its server)
seed=root/'server/cosmetics-seed/assets'; out=res/'assets/velo-client'
for d in ('cosmetics','emotes','pets','textures'):
    shutil.copytree(seed/d,out/d,dirs_exist_ok=True)
man=out/'remote-assets.json'
missing=[k for k in json.loads(man.read_text()) if not (out/k).exists()]
assert not missing, 'missing models: %s'%missing[:5]
man.write_text('{}')
badge=res/'assets/velo-client/textures/font/badge_glyph.png'
assert badge.exists(), 'nametag badge not found'
shutil.copy(here/'assets/badge.png',badge)  # fox beside nametags
# Cosmetical Unbound
import hashlib
REPO_SHA='85919bfe46f835051c5746aac54c8a45c23ba701'
cs=root/'server/cosmetics-seed'; seeddata=json.loads((cs/'seed.json').read_text(encoding='utf-8'))
kith=res/'kith'; (kith/'files').mkdir(parents=True,exist_ok=True)
items=[]; capes={}
for it in seeddata['items']:
    if it.get('status')=='hidden' or it.get('type') not in ('wear','shield','cape'): continue
    if it['type']=='cape':
        g=it['files'].get('gif','').replace('client/capes/','client-capes/')
        if g and (cs/g).is_file():
            capes[it['id']]={'name':it['name'],'url':'https://raw.githubusercontent.com/velo345/velo-client/%s/server/cosmetics-seed/%s'%(REPO_SHA,g)}
        continue
    files={}
    for role,path in it['files'].items():
        if role=='sheet': continue
        data=(cs/path).read_bytes(); h=hashlib.sha256(data).hexdigest()
        (kith/'files'/h).write_bytes(data); files[role]=h
    items.append(dict(it,files=files,price=0,status='released',inStore=True))
assert items and capes
(kith/'catalog.json').write_text(json.dumps({'items':items,'collections':seeddata.get('collections',[])}))
(kith/'capes.json').write_text(json.dumps(capes))
shutil.copy(here/'assets/kontributer.gif',kith/'kontributer.gif')
shutil.copy(here/'java/KithCapes.java',C/'cosmetics/KithCapes.java')
K='net.veloclient.velo.client.cosmetics.KithCapes'
CAT='cosmetics/CosmeticsCatalog.java'
at_start(CAT,r'public static void refresh\(boolean force\)',"""if (true) {
    if (!loaded) {
        try { apply(JsonParser.parseString(KithCapes.text("/kith/catalog.json")).getAsJsonObject()); }
        catch (Exception e) { loaded = true; VeloClient.LOGGER.warn("Kith catalog failed", e); }
    }
    return;
}""")
at_start(CAT,r'public static boolean loaded\(\)','if (true) return false;')
at_start(CAT,r'public static List<Item> items\(\)','if (!loaded) refresh(false);')
at_start(CAT,r'public static Optional<Item> item\(String id\)','if (!loaded) refresh(false);')
at_start(CAT,r'public static Path file\(String sha256, boolean allowPreview\)','Path kithFile = KithCapes.bundled(sha256, cacheDir());\nif (kithFile != null) return kithFile;')
at_start('network/VeloUserRegistry.java',r'public static String capeIdFor\(UUID uuid, String username\)','if (%s.isKontributer(username)) return "kith:kontributer";'%K)
at_start('cosmetics/RemoteCapeCache.java',r'public static Optional<CapeDefinition> resolve\(String capeId\)','if ("kith:kontributer".equals(capeId)) return KithCapes.kontributer();')
at_start('VeloClientMod.java',r'public void onInitializeClient\(\)',K+'.init();')
# New Year Mode replaces Velo's Christmas Mode and Winter Mode
shutil.rmtree(C.parent/'dev/christmas')
for f in ['dev/mixin/ChristmasSnowMixin.java','dev/mixin/ChristmasHideStandMixin.java']:
    (C.parent/f).unlink()
shutil.rmtree(res/'resourcepacks/velo_christmas')
shutil.rmtree(res/'assets/velo-client/textures/christmas')
def cut(p,pattern,new='',count=1):
    t=p.read_text(encoding='utf-8')
    t,n=re.subn(pattern,new,t)
    assert n==count, '%s: %d matches for %s'%(p.name,n,pattern)
    p.write_text(t,encoding='utf-8')
cut(res/'velo-client.features.mixins.json',r'\s*"Christmas(?:HideStand|Snow)Mixin",?','',2)
cut(C/'modules/performance/ParallelExtract.java',r',\s*// dev Christmas:[^\n]*\s*"ChristmasHideStandMixin"\);',');')
cut(C.parent/'dev/VeloDev.java',r'(?:[ \t]*[^\n]*dev\.christmas\.[^\n]*\n)+',
    '\t\tModuleRegistry.register(new net.veloclient.velo.dev.newyear.NewYearModule());\n'
    '\t\tnet.veloclient.velo.dev.newyear.NewYearModule.register();\n')
cut(root/'src/main/java/net/veloclient/velo/module/Module.java',r'"christmas"','"new-year-mode"')
(C.parent/'dev/newyear').mkdir()
for f in ('NewYearModule.java','NewYearFireworks.java'):
    shutil.copy(here/'java'/f,C.parent/'dev/newyear'/f)
# ---- Kith+, Locker capes, update notice, streak ----
KP='net.veloclient.velo.client.kith.KithPlus'
def sub(rel,old,new,count=1):  # replace every occurrence, and insist on how many there are
    p=C/rel; t=p.read_text(encoding='utf-8')
    n=t.count(old); assert n==count, '%s: %d of %r'%(rel,n,old)
    p.write_text(t.replace(old,new),encoding='utf-8')
(C/'kith').mkdir()
for f in ('KithPlus','KithUpdate','KithStreak','StreakScreen','KithCapeTile'):
    shutil.copy(here/'java'/(f+'.java'),C/'kith'/(f+'.java'))
(kith/'version.txt').write_text(json.loads((here/'version.json').read_text())['version'])
at_start('VeloClientMod.java',r'public void onInitializeClient\(\)',
    'net.veloclient.velo.client.kith.KithUpdate.init();\nnet.veloclient.velo.client.kith.KithStreak.init();')
sub('../dev/VeloDev.java','ModuleRegistry.register(new net.veloclient.velo.dev.tweaks.GlintColorizerModule());',
    'net.veloclient.velo.client.kith.StreakScreen.register();\n\t\tModuleRegistry.register(new net.veloclient.velo.dev.tweaks.GlintColorizerModule());')

# still pictures (first frame) of every cape: Locker tiles, and what players without Kith+ wear
try:
    from PIL import Image
except ImportError:
    import subprocess
    subprocess.check_call([sys.executable,'-m','pip','install','--quiet','--break-system-packages','pillow'])
    import site, importlib
    site.addsitedir(site.getusersitepackages()); importlib.invalidate_caches()  # pip made a folder Python hadn't seen
    from PIL import Image
thumbs=out/'textures/kith'; thumbs.mkdir(parents=True,exist_ok=True)
def thumb(src,name):
    assert re.fullmatch(r'[a-z0-9_.-]+',name), name
    Image.open(src).convert('RGBA').resize((256,128),Image.BOX).save(thumbs/(name+'.png'),optimize=True)
for it in seeddata['items']:
    if it['id'] in capes: thumb(cs/it['files']['gif'].replace('client/capes/','client-capes/'),it['id'])
thumb(here/'assets/kontributer.gif','kontributer')

# membership comes from plus.json and nowhere else
for rel,head in [('network/StoreClient.java',r'public static boolean plus\(\)'),
                 ('plus/PlusAccess.java',r'public static boolean allowed\(\)'),
                 ('namestyle/NameStyles.java',r'public static boolean plus\(\)')]:
    at_start(rel,head,'if (true) return %s.member();'%KP)
at_start('plus/PlusAccess.java',r'public static void refresh\(\)','if (true) return;')
at_start('network/VeloUserRegistry.java',r'public static boolean isPlus\(UUID uuid, String username\)','if (%s.isMember(username)) return true;'%KP)
at_start('network/VeloUserRegistry.java',r'public static boolean isPlusName\(String name\)','if (%s.isMember(name)) return true;'%KP)
for head in (r'public static boolean isKnownVeloName\(String text, String ownName\)',r'public static boolean isPlus\(String text, String ownName\)'):
    at_start('gui/VeloBadge.java',head,'if (%s.namedIn(text)) return true;'%KP)
# animated capes are Kith+ only, Kontributer is for contributors: checked where the worn cape is read
K2='net.veloclient.velo.client.cosmetics.KithCapes'
at_start('cosmetics/CapeManager.java',r'public static Optional<CapeDefinition> equipped\(\)',
    'if (true) return Optional.ofNullable(equippedCapeId).map(LIBRARY::get).filter(CapeManager::usable).map(KithCapes::allowed);')
sub('cosmetics/CapeManager.java','previewOverride != null ? Optional.of(previewOverride)',
    'previewOverride != null ? Optional.ofNullable(KithCapes.allowed(previewOverride))')

# hidden: everything that needs Velo's server, the screen customization and every way to buy
at_start('gui/title/ScreenLook.java',r'public static boolean plus\(\)','if (true) return false;')
for head in (r'public static void tick\(\)',r'public static void onStop\(\)'):
    at_start('cloud/CloudSync.java',head,'if (true) return;')
sub('gui/title/PauseMenu.java','net.veloclient.velo.client.hosting.WorldHosting.canHost()','false && net.veloclient.velo.client.hosting.WorldHosting.canHost()')
sub('gui/title/TitleMenu.java','rows.add(new Row(discoverRow, Text.literal("Discover"), "NEW", true, false, false));',';')
sub('gui/title/TitleMenu.java','round.add(new Segment(discoverRow, "Discover", "compass"));',';')
M='gui/media/MediaScreen.java'
t=(C/M).read_text(encoding='utf-8')
t,n=re.subn(r'hits\.add\(iconPill\(context, x \+ width - 324, y, 104, "share".*?share\(\);\s*\}\)\);','',t,flags=re.S); assert n==1, 'share button'
(C/M).write_text(t,encoding='utf-8')
at_start('gui/store/StoreScreen.java',r'protected void layoutContent\(\)','if (true) { this.close(); return; }')
sub('social/VeloCommands.java','openLater(() -> new StoreScreen(null));','VeloChat.info("Kith Launcher has no store.");')
sub('social/VeloCommands.java','/velo coins - your coins   /velo store | map','/velo map')
at_start('social/VeloCommands.java',r'private static void plusStatus\(\)',
    'if (true) { VeloChat.info(%s.member() ? "Kith+ is active." : "Kith+ is locked. See Locker > Streak."); return; }'%KP)
L='gui/CapeEquipScreen.java'
at_start(L,r'private void renderGetMore\(','if (true) return;')
at_start(L,r'private boolean getMoreClick\(','if (true) return false;')
t=(C/L).read_text(encoding='utf-8')
t,n=re.subn(r'if \(definition\.animated\(\) && !plus\) \{\s*entries\.add\(new [^\n]*"Get Kith\+ \(animated cloaks\)".*?\n\t\t\}\n','',t,flags=re.S); assert n==1, 'get plus entry'
(C/L).write_text(t,encoding='utf-8')
for old in ('{"Kith Cloaks", "My Uploads", "Community"}','{"Kith", "Uploads", "Community"}'):
    sub(L,old,old.replace(', "Community"',''))
# Kith Cloaks tab: every /kithcape cape
sub(L,'cloakCounts[0] = cloaksOf(0).size();',"""cloakCounts[0] = net.veloclient.velo.client.cosmetics.KithCapes.ids().size();
		net.veloclient.velo.client.kith.KithPlus.refresh();""")
sub(L,'for (CapeDefinition definition : cloaksOf(cloakTab)) {',"""if (cloakTab == 0) {
			String wornSource = CapeManager.equippedSourceItemId().orElse(null);
			for (String kithId : net.veloclient.velo.client.cosmetics.KithCapes.ids()) {
				boolean worn = net.veloclient.velo.client.cosmetics.KithCapes.isWorn(kithId, wornSource);
				var tile = new net.veloclient.velo.client.kith.KithCapeTile(capeTileW, regionTileH, kithId, worn, () -> {
					if (worn) {
						CapeManager.unequip();
						selectedId = null;
						layoutContent();
						return;
					}
					net.veloclient.velo.client.cosmetics.KithCapes.select(kithId, line -> status = Text.literal(line), () -> {
						selectedId = CapeManager.equipped().map(CapeDefinition::id).orElse(null);
						if (this.client.currentScreen == this) {
							layoutContent();
						}
					});
				});
				addSelectableChild(tile);
				scrollRegion.addRow(tile);
			}
		}
		for (CapeDefinition definition : cloakTab == 0 ? java.util.List.<CapeDefinition>of() : cloaksOf(cloakTab)) {""")
sub(L,'if (cloakTab == 0 && scrollRegion.rowsSnapshot().isEmpty()) {','if (false) {')
sub('gui/NameStyleScreen.java','button(context, x + w - 92, y + 10, 82, 20, "Get Kith+", true, mouseX, mouseY, () -> {',
    'if (false) button(context, x + w - 92, y + 10, 82, 20, "", true, mouseX, mouseY, () -> {')
t=(C/'gui/EmoteLockerScreen.java').read_text(encoding='utf-8')
t,n=re.subn(r'button\(context, ix, y \+ 92, buttonW, "Get more".*?\n\t\t\}\);\n','',t,flags=re.S); assert n==1, 'emote get more'
(C/'gui/EmoteLockerScreen.java').write_text(t.replace('No emotes yet - get some in the Store.','No emotes yet.'),encoding='utf-8')
sub('gui/EmoteWheelScreen.java','No emotes yet - click here to get some in the Store','No emotes yet - click here to pick some')
sub('gui/EmoteWheelScreen.java','net.veloclient.velo.client.gui.store.StoreScreen.showEmotes();','')
sub('gui/EmoteWheelScreen.java','this.client.setScreen(new net.veloclient.velo.client.gui.store.StoreScreen(null));',
    'this.client.setScreen(new EmoteLockerScreen(null));')
N='../dev/notes/NoteEditScreen.java'
sub(N,' - try it free for 7 days in the Store.','.',3)
Q='modules/qol/ClipsModule.java'
sub(Q,', auto clips and share links.",','.",')
sub(Q,'A 2-5 minute 1080p60 buffer, auto clips and share links. Get it in the Store.','A 2-5 minute 1080p60 buffer with auto clips.')
# Clips Pro needs a desktop FFmpeg: off and out of sight on phones
sub(Q,'boolean usePro = isEnabled() && pro &&','boolean usePro = isEnabled() && pro && !%s.phone() &&'%KP)
sub(Q,'boolean plus = net.veloclient.velo.client.namestyle.NameStyles.plus();\n\t\t\t\tif',
    'boolean plus = net.veloclient.velo.client.namestyle.NameStyles.plus() && !%s.phone();\n\t\t\t\tif'%KP)
sub(Q,'public List<ConfigField> configFields() {',"""public List<ConfigField> configFields() {
		return allFields().stream().filter(f -> !%s.phone() || !f.label().contains("Pro")).toList();
	}

	private List<ConfigField> allFields() {"""%KP)
sub('cosmetics/CapeManager.java','Animated cloaks are Kith Store items and can\'t be exported','Animated cloaks can\'t be exported')
sub('cosmetics/CapeManager.java','Animated cloaks are only available from the Kith Store','Animated cloak bundles can\'t be imported')
sub('gui/widget/VeloCapeTile.java','"VELO+ SHOWS"','"KITH+ SHOWS"')
sub('../dev/pets/PetsModule.java',' Get pets in the Store.','')
sub('modules/cosmetics/EmotesModule.java',' Get emotes in the Store.','')
print('Kith rebrand applied')
