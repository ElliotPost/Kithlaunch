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
print('Kith rebrand applied')
