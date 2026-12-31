"""Build original meshes and procedural materials. Run with Python, Pillow, NumPy and SciPy."""
from pathlib import Path
import math,json,re
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import gaussian_filter
from math import sin,cos,pi
root=Path(__file__).resolve().parents[1]/'common/src/main/resources'
a=root/'assets/academycraft_ca'
data=root/'data/academycraft_ca'
def save(path,value):
    path.parent.mkdir(exist_ok=True,parents=True)
    path.write_text(json.dumps(value,indent=2,ensure_ascii=False)+'\n',encoding='utf8')
def font(sz):
    return ImageFont.truetype(str(a/'type/barlow-condensed.ttf'),sz)
def texture(name,pix):
    path=a/'textures'/(name+'.png')
    path.parent.mkdir(exist_ok=True,parents=True)
    Image.fromarray(np.uint8(np.clip(pix,0,255))).save(path)
def relief():
    n=1024
    y,x=np.mgrid[:n,:n]-511.5
    r=np.hypot(x,y)
    h=np.zeros_like(x)
    for radius,width,amount in [(499,6,15),(483,2,4),(478,1.6,3),(373,1.6,1.6)]:
        h+=np.exp(-((r-radius)/width)**2)*amount
    h+=np.sin(132*np.arctan2(y,x))*.85*(r>503)
    def cast(cb,blur,height):
        im=Image.new('L',(n,n))
        cb(ImageDraw.Draw(im))
        h[:]+=gaussian_filter(np.array(im,dtype=float)/255,blur)*height
    def legend(d):
        def arc(text,rad,span,up):
            for i,c in enumerate(text):
                theta=(i/(len(text)-1)-.5)*span
                xx=round(512+rad*sin(theta)); yy=round(512-rad*cos(theta)*(1 if up else -1))
                im=Image.new('L',(104,104))
                ImageDraw.Draw(im).text((52,52),c,255,font(74 if up else 62),anchor='mm')
                im=im.rotate(-math.degrees(theta)*(1 if up else -1),Image.Resampling.BICUBIC)
                d.bitmap((xx-52,yy-52),im,fill=255)
        arc('L I B E R T Y',436,2.06,True)
        arc('QUARTER  DOLLAR',430,1.86,False)
        for i in range(13):
            t=2*pi*i/13
            if abs(sin(t))>.84:
                xx=512+435*sin(t);yy=512-435*cos(t)
                d.polygon([(xx+sin(j*pi/5)*(19 if j%2==0 else 8),yy-cos(j*pi/5)*(19 if j%2==0 else 8)) for j in range(10)],255)
        for xx,yy,t,sz in [(255,560,'IN GOD',36),(254,602,'WE TRUST',36),(795,643,'CA',44),(520,828,'2026',57)]:
            d.text((xx,yy),t,255,font(sz),anchor='mm')
    cast(legend,1.6,7)
    def bust(d):
        d.polygon([(345,344),(377,276),(473,219),(604,238),(682,309),(694,428),(644,515),(625,565),(637,620),(721,689),(750,751),(645,780),(522,776),(315,743),(372,703),(460,651),(465,603),(401,605),(372,590),(363,561),(369,537),(350,525),(357,512),(345,502),(362,475),(321,463),(317,453),(362,394)],245)
        d.ellipse((366,241,677,538),228)
        d.polygon([(629,506),(739,477),(713,550),(755,612),(691,604),(672,674),(646,617)],178)
    cast(bust,4,9);cast(bust,29,21)
    def detail(d):
        d.line([(350,355),(394,334),(454,360),(413,355),(368,377)],244,12)
        d.line([(369,381),(429,371),(407,388),(385,386)],220,9)
        d.line([(323,452),(364,447),(394,460)],255,8)
        d.line([(349,502),(387,496),(411,501)],255,6)
        d.line([(362,521),(395,518)],200,5)
        d.arc((522,369,589,484),188,460,255,11)
        d.arc((534,387,578,472),221,398,170,6)
        d.line([(381,594),(479,578),(536,530)],208,8)
        d.line([(460,648),(519,608),(580,491)],236,12)
        for i in range(7):
            d.arc((355-i*3,207+i*6,615-i*4,417+i*4),188,333,240,8)
            d.arc((475+i*7,217+i*4,706+i*3,473+i*3),248,398,205,10)
            d.arc((329+i*12,618+i*6,795-i*10,802+i*5),195,334,231,9)
        for xx,yy in [(626,401),(641,447),(620,489),(593,517),(628,540),(666,529),(691,568),(674,601),(596,316),(552,298),(511,277),(457,272)]:
            for j in (10,21,31):d.arc((xx-j,yy-j,xx+j,yy+j),-72,225,239,7)
    cast(detail,2.4,7);cast(detail,6,6)
    h+=12*np.exp(-((x+70)**2/9400+(y+61)**2/4200))
    h-=9*np.exp(-((x+115)**2/850+(y+131)**2/126))
    dy,dx=np.gradient(h)
    g=np.random.default_rng(1903)
    light=(.64+.68*dy+.42*dx)/np.sqrt(1+dx*dx+dy*dy)
    val=58+130*light+96*np.maximum(0,light)**10+8*np.cos((x-y)*.027)+6*np.sin(.01*x)+g.normal(0,3,x.shape)
    val-=np.clip((gaussian_filter(h,6)-h)*6,-8,20)
    texture('item/medallion',np.stack([val*.96,val*.989,val*1.04,(r<=511)*255],axis=-1))
relief()
palette={'enamel':(198,216,224),'silver':(117,146,171),'graphite':(28,45,66),'inset':(9,19,35),'pad':(64,95,124),
         'aqua':(55,191,214),'ice':(116,224,242),'canopy':(19,72,105),'rail':(164,180,192),'gold':(194,125,59)}
for name,color in palette.items():
    y,x=np.mgrid[:64,:64]
    v=1+.03*np.cos(x/5)+.085*np.cos(.08*y)+np.random.default_rng(782).normal(0,.013,x.shape)
    if name=='canopy':v+=.85*np.exp(-((y-19)/6)**2)+.23*np.exp(-((x-11)/4)**2)
    texture('block/ca_'+name,np.array(color)*v[:,:,None])
mesh=a/'models/block'
(mesh/'ca.mtl').write_text(''.join('newmtl '+s+'\nKa 0 0 0\nKd 1 1 1\nmap_Kd academycraft_ca:block/ca_'+s+'\n\n' for s in palette))
class Obj:
    def __init__(self):
        self.vertices={}; self.groups={}
    def face(self,m,*pts):
        ids=[self.vertices.setdefault(tuple(round(c,5) for c in v),len(self.vertices)+1) for v in pts]
        self.groups.setdefault(m,[]).append('f '+' '.join(f'{i}/{j+1}' for j,i in enumerate(ids)))
    def box(self,m,x,y,z,X,Y,Z):
        a,b,c,d=(x,y,z),(X,y,z),(X,Y,z),(x,Y,z)
        e,f,g,h=(x,y,Z),(X,y,Z),(X,Y,Z),(x,Y,Z)
        for v in [(d,c,b,a),(e,f,g,h),(a,e,h,d),(b,c,g,f),(d,h,g,c),(a,b,f,e)]:self.face(m,*v)
    def dump(self,name):
        lines=['mtllib ca.mtl','vt 0 0','vt 1 0','vt 1 1','vt 0 1']
        for v in self.vertices:lines.append('v '+' '.join(str(x) for x in v))
        for m,faces in self.groups.items():lines+=['usemtl '+m]+faces
        (mesh/(name+'.obj')).write_text('\n'.join(lines)+'\n')
        save(mesh/(name+'.json'),{'loader':'neoforge:obj','model':'academycraft_ca:models/block/'+name+'.obj','automatic_culling':False,'emissive_ambient':False,'textures':{'particle':'academycraft_ca:block/ca_graphite'}})
def pod(part):
    obj=Obj(); box=obj.box
    lo,hi={'head':(-.28,1),'foot':(0,1.28),'full':(-.78,1.78)}[part]
    offset={'head':-.5,'foot':.5,'full':0}[part]
    def plate(m,z,Z,width,y,Y):
        z=max(z-offset,lo);Z=min(Z-offset,hi)
        if Z>z:box(m,.5-width,y,z,.5+width,Y,Z)
    def arch(m,z,Z,w,h,r=.045,sill=.58,steps=32):
        z=max(z-offset,lo);Z=min(Z-offset,hi)
        if Z<=z:return
        def p(i,z,inner):
            t=pi*i/steps
            return (.5+(w-inner)*cos(t),sill+(h-inner)*sin(t),z)
        for i in range(steps):
            A,B,C,D=p(i,z,0),p(i+1,z,0),p(i+1,Z,0),p(i,Z,0)
            E,F,G,H=p(i,z,r),p(i+1,z,r),p(i+1,Z,r),p(i,Z,r)
            obj.face(m,A,B,C,D);obj.face('graphite',E,H,G,F)
            obj.face(m,A,E,F,B);obj.face(m,D,C,G,H)
    plate('inset',-.69,1.69,.49,.04,.16)
    plate('silver',-.73,1.73,.532,.16,.23)
    plate('graphite',-.75,1.75,.564,.23,.48)
    plate('pad',-.72,1.72,.43,.48,.511)
    plate('enamel',-.68,-.32,.31,.511,.608)
    plate('graphite',-.76,-.692,.506,.48,.93)
    plate('silver',1.69,1.75,.52,.48,.59)
    for j in range(10):
        plate('pad',-.29+.192*j,-.106+.192*j,.388,.51,.532)
    for side in [-1,1]:
        def trim(m,z,Z,x,X,y,Y):
            z=max(z-offset,lo);Z=min(Z-offset,hi)
            if Z>z:box(m,.5+(x if side==1 else -X),y,z,.5+(X if side==1 else -x),Y,Z)
        trim('aqua',-.725,1.725,.525,.57,.297,.322)
        trim('enamel',-.74,1.74,.45,.599,.415,.57)
        trim('graphite',-.745,1.745,.427,.56,.57,.618)
        trim('ice',-.695,1.697,.56,.579,.557,.582)
        for j in range(8):
            z=-.71+j*.303
            trim('silver',z,z+.284,.56,.582,.325,.41)
        for j in range(3):
            z=-.62+j*1.003
            trim('graphite',z,z+.22,.58,.613,.19,.427)
            trim('inset',z+.02,z+.2,.613,.618,.23,.39)
            for b in range(4):trim('aqua',z+.036+b*.04,z+.055+b*.04,.618,.621,.259,.349)
        trim('silver',.24,.63,.54,.606,.608,.67)
        trim('inset',.27,.6,.552,.611,.624,.657)
        trim('aqua',.29,.49,.611,.615,.63,.65)
    arch('canopy',-.736,.035,.535,.704,.039)
    arch('canopy',.035,.208,.526,.69,.039)
    for z in [-.765,-.496,-.122,.185]:
        arch('enamel',z,z+.083,.594,.759,.086)
        arch('graphite',z+.082,z+.105,.574,.73,.059)
        arch('ice',z+.083,z+.098,.596,.76,.032)
    arch('graphite',1.324,1.753,.54,.28,.042)
    arch('silver',1.36,1.734,.565,.322,.044)
    arch('enamel',1.317,1.393,.58,.353,.061)
    arch('aqua',1.403,1.431,.573,.337,.032)
    arch('enamel',1.693,1.764,.585,.368,.064)
    obj.dump('ability_developer'+{'full':'_kit','foot':'','head':'_head'}[part])
for mode in ('head','foot','full'):pod(mode)
display={'gui':{'rotation':[27,41,0],'translation':[0,-.8,0],'scale':[.46]*3},'ground':{'scale':[.29]*3},
         'firstperson_righthand':{'rotation':[18,65,0],'scale':[.35]*3},'thirdperson_righthand':{'rotation':[0,90,0],'scale':[.3]*3}}
item=json.loads((mesh/'ability_developer_kit.json').read_text());item['display']=display
save(a/'models/item/ability_developer.json',item)
coin=a/'models/item/railgun_coin.json'
model=json.loads(coin.read_text());model['display']['gui']['scale']=[.48]*3
model.pop('overrides',None)
model['textures']['rim']='academycraft_ca:block/ca_rail'
for k in ['firstperson_righthand','firstperson_lefthand']:model['display'][k]['scale']=[.27]*3
for i in range(92):
    t=pi*(i+.5)/92
    x,y=8+7.987*cos(t),8+7.987*sin(t)
    for xx,yy in [(x,y),(16-x,16-y)]:
        model['elements'].append({'from':[round(xx-.05,4),round(yy-.05,4),7.36],'to':[round(xx+.05,4),round(yy+.05,4),8.64],
         'faces':{key:{'texture':'#ridge'} for key in ['east','south','west','north','up','down']}})
model['textures']['ridge']='academycraft_ca:block/ca_enamel'
model['elements']=model['elements'][:next(i for i,e in enumerate(model['elements']) if 'north' in e['faces'])+1]+model['elements'][-184:]
coin.write_text(json.dumps(model,separators=(',',':'))+'\n')

code=(root.parents[0]/'java/dev/canalpa/academy/Grid.java').read_text()
def ids(key):return re.findall(r'"([a-z0-9_]+)"',code.split('String[] '+key+'={')[1].split('};')[0])
lang=json.loads((a/'lang/en_us.json').read_text(encoding='utf8'))
ns='academycraft_ca:'
def label(s):
    return s.replace('_',' ').title().replace('Ac Rf','RF').replace('Imag ','Imaginary ').replace('Reso ','Resonance ').replace(' Gen',' Generator').replace('Windgen ','Wind Turbine ')
for i,name in enumerate(ids('kinds')):
    lang['block.academycraft_ca.'+name]=label(name)
    save(a/'blockstates'/(name+'.json'),{'variants':{'':{'model':ns+'block/'+name}}})
    drop={'crystal_ore':'crystal_low','reso_ore':'reso_crystal','imagsil_ore':'imag_silicon_piece'}.get(name,name)
    save(data/'loot_table/blocks'/(name+'.json'),{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':ns+drop}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]})
    save(a/'models/item'/(name+'.json'),{'parent':ns+'block/'+name})
    if name.endswith('_ore') or name in ('constraint_metal','imag_phase'):
        y,x=np.mgrid[:128,:128]
        s=np.random.default_rng(i)
        z=gaussian_filter(s.normal(0,1,(128,128)),4)
        color=[(65,177,255),(161,138,244),(47,245,219),(228,181,101),(147,215,237)][i-16]
        pixel=np.full((128,128,3),103.)
        pixel+=gaussian_filter(s.normal(0,1,(128,128)),2)[:,:,None]*123
        if name.endswith('_ore'): pixel[z>.074]=color
        else:pixel[:]=np.array(color)*(1+.11*np.cos(x*.12)+.1*np.sin(y*.4+x*.06))[:,:,None]
        texture('block/'+name,pixel)
        save(mesh/(name+'.json'),{'parent':'minecraft:block/cube_all','textures':{'all':ns+'block/'+name}})
        continue
    im=Image.new('RGB',(256,256),(21,37,60));d=ImageDraw.Draw(im)
    color=['#70d8f1','#768aff','#5cdabc','#ffbf60'][i%4]
    d.rounded_rectangle((4,4,251,251),16,'#586e84','#9ebcd3',3)
    d.rounded_rectangle((9,8,246,246),12,'#263c52','#101b2c',3)
    d.rounded_rectangle((22,19,234,237),8,'#112336','#4a6884',2)
    d.text((35,35),'CA    /    '+str(i+1).zfill(2),color,font(18))
    d.text((128,183),label(name).upper(), '#cbddeb',font(17),anchor='mm')
    for z in range(6):d.rounded_rectangle((39+z*31,205,64+z*31,211),2,color if z<=i%5 else '#40516c')
    for j in range(4):d.arc((77+j*8,62+j*8,179-j*8,164-j*8),i*21+j*47,270+i*21+j*47,fill=color if j%2==0 else '#3c6277',width=4)
    d.polygon([(125,94),(142,94),(130,110),(145,110),(115,133),(121,116),(110,116)],color)
    im.save(a/'textures/block'/(name+'.png'))
    m=Obj(); box=m.box
    box('graphite',.023,.02,.024,.977,.982,.976)
    box('silver',0,.06,0,1,.12,1)
    box('silver',0,.866,0,1,.926,1)
    box('aqua',.008,.13,.008,.992,.151,.992)
    for x in [0,.89]:
        for z in [0,.89]:box('enamel',x,.012,z,x+.11,.985,z+.11)
    if name=='solar_gen':
        for x in range(5):
            for z in range(5):box('canopy',.012+x*.196,.985,.012+z*.196,.202+x*.196,1,.202+z*.196)
    else:
        box('pad',.145,.978,.145,.855,.992,.855)
        box('graphite',.184,.988,.184,.816,1,.816)
        for z in range(6):box('aqua' if z==i%6 else 'silver',.236,1,.239+z*.092,.764,1.011,.292+z*.092)
    for z in (.019,.981):
        A,B,C,D=(.132,.841,z),(.868,.841,z),(.868,.177,z),(.132,.177,z)
        m.face(name,*((B,A,D,C) if z>.5 else (A,B,C,D)))
    for x in (.017,.983):
        A,B,C,D=(x,.841,.13),(x,.841,.87),(x,.177,.87),(x,.177,.13)
        m.face(name,*((B,A,D,C) if x<.5 else (A,B,C,D)))
    m.dump(name)
    with (mesh/'ca.mtl').open('a') as out:out.write('newmtl '+name+'\nKa 0 0 0\nKd 1 1 1\nmap_Kd academycraft_ca:block/'+name+'\n\n')
    path=a/'models/item'/(name+'.json')
    model=json.loads((mesh/(name+'.json')).read_text())
    model['display']={'gui':{'rotation':[27,44,0],'scale':[.64]*3},'firstperson_righthand':{'rotation':[0,45,0],'scale':[.42]*3},'thirdperson_righthand':{'scale':[.36]*3}}
    save(path,model)
for i,n in enumerate(ids('materials')):
    lang['item.academycraft_ca.'+n]=label(n)
    im=Image.new('RGBA',(128,128));d=ImageDraw.Draw(im)
    c=['#7dadde','#42d4fb','#a592f2','#439aec','#52e1c3','#d69665'][i%6]
    if 'crystal' in n or 'piece' in n:
        d.polygon([(8,44),(47,20),(120,30),(77,104),(56,116)],c,'#bfe6f6',4)
        d.polygon([(8,44),(71,54),(56,116)],'#45628a')
        d.polygon([(47,20),(71,54),(120,30)],'#d4e8ff')
        d.line([(71,54),(56,116)],'#fffaff',4)
    elif 'ingot' in n or 'plate' in n:
        d.polygon([(5,70),(80,25),(119,44),(124,73),(50,114),(5,99)],'#30445d','#96b8ce',3)
        d.polygon([(5,70),(80,25),(119,44),(50,87)],c,'#ceeaff',4)
        d.line([(52,88),(52,109)],'#c3e6f6',4)
    else:
        d.rounded_rectangle((15,11,112,116),14,'#182a41',c,5)
        for j in range(5):
            x=23+j*17;d.rectangle((x,4,x+8,18),'#daa669');d.rectangle((x,108,x+8,124),'#ad8957')
        d.ellipse((33,31,95,95),'#425c78',c,3)
        d.text((64,62),str(i+1).zfill(2),'#f7ffff',font(33),anchor='mm')
    im.save(a/'textures/item'/(n+'.png'))
    save(a/'models/item'/(n+'.json'),{'parent':'minecraft:item/generated','textures':{'layer0':ns+'item/'+n}})
save(a/'lang/en_us.json',lang)
save(root/'data/minecraft/tags/block/mineable/pickaxe.json',{'replace':False,'values':[ns+n for n in ids('kinds')+['ability_developer']]})

# Survival recipes use ordinary crafting and the two industrial processors.
def recipe(key,items,count=1,alt=None):
    inputs=[{'item':s if ':' in s else ns+s} for s in items.split()]
    assert 0<len(inputs)<=9
    save(data/'recipe'/((alt or key)+'.json'),{'type':'minecraft:crafting_shapeless','category':'misc','ingredients':inputs,'result':{'id':ns+key,'count':count}})
for key,ingredients in {
'machine_frame':'minecraft:iron_ingot minecraft:iron_ingot minecraft:copper_ingot minecraft:glass minecraft:iron_ingot minecraft:redstone',
'solar_gen':'machine_frame minecraft:daylight_detector minecraft:copper_ingot minecraft:amethyst_shard',
'cat_engine':'machine_frame minecraft:furnace minecraft:bread minecraft:iron_ingot',
'phase_gen':'machine_frame energy_unit resonance_component matter_unit',
'windgen_base':'machine_frame magnetic_coil','windgen_pillar':'minecraft:iron_ingot minecraft:iron_ingot minecraft:copper_ingot',
'windgen_main':'machine_frame windgen_fan magnetic_coil energy_unit',
'windgen_fan':'reinforced_iron_plate reinforced_iron_plate reinforced_iron_plate magnetic_coil',
'node_basic':'machine_frame energy_unit minecraft:redstone_torch',
'node_standard':'node_basic energy_unit resonance_component','node_advanced':'node_standard mat_core_1 crystal_pure',
'matrix':'machine_frame mat_core_2 resonance_component magnetic_coil',
'metal_former':'machine_frame minecraft:piston minecraft:iron_block minecraft:stonecutter',
'imag_fusor':'machine_frame minecraft:blast_furnace magnetic_coil minecraft:quartz',
'ability_interferer':'node_basic brain_component minecraft:comparator',
'ac_rf_input':'machine_frame minecraft:redstone magnetic_coil energy_convert_component',
'ac_rf_output':'ac_rf_input minecraft:redstone_torch',
'energy_unit':'minecraft:redstone_block minecraft:copper_ingot minecraft:quartz',
'matter_unit':'minecraft:bucket reinforced_iron_plate',
'wafer':'imag_silicon_ingot minecraft:quartz',
'calc_chip':'wafer minecraft:redstone_torch minecraft:gold_nugget',
'data_chip':'wafer minecraft:comparator',
'silbarn':'wafer wafer imag_silicon_ingot',
'resonance_component':'reso_crystal magnetic_coil',
'energy_convert_component':'calc_chip magnetic_coil',
'brain_component':'calc_chip data_chip info_component',
'info_component':'data_chip minecraft:quartz',
'mat_core_0':'calc_chip constraint_plate','mat_core_1':'mat_core_0 info_component crystal_normal',
'mat_core_2':'mat_core_1 constraint_plate crystal_pure silbarn',
'imag_phase':'crystal_low minecraft:water_bucket reso_crystal',
'constraint_metal':'constraint_ingot constraint_ingot constraint_ingot constraint_ingot constraint_ingot constraint_ingot constraint_ingot constraint_ingot constraint_ingot',
}.items():recipe(key,ingredients,3 if key=='windgen_pillar' else 1)
recipe('constraint_ingot','constraint_metal',9,'unpack_constraint')
for name,count,top in [('imagsil_ore',12,88),('crystal_ore',8,52),('reso_ore',5,28)]:
    cfg={'type':'minecraft:ore','config':{'size':6,'discard_chance_on_air_exposure':.2,'targets':[
        {'target':{'predicate_type':'minecraft:tag_match','tag':'minecraft:'+tag+'_ore_replaceables'},'state':{'Name':ns+name}}
        for tag in ('stone','deepslate')]}}
    save(data/'worldgen/configured_feature'/(name+'.json'),cfg)
    save(data/'worldgen/placed_feature'/(name+'.json'),{'feature':ns+name,'placement':[
        {'type':'minecraft:count','count':count},{'type':'minecraft:in_square'},
        {'type':'minecraft:height_range','height':{'type':'minecraft:uniform','min_inclusive':{'absolute':-58},'max_inclusive':{'absolute':top}}},
        {'type':'minecraft:biome'}]})
    save(data/'neoforge/biome_modifier'/(name+'.json'),{'type':'neoforge:add_features','biomes':'#minecraft:is_overworld','features':[ns+name],'step':'underground_ores'})
for category in ('ores','ores_in_ground/stone'):
    save(root/'data/c/tags/block'/(category+'.json'),{'replace':False,'values':[ns+x for x in ids('kinds') if x.endswith('_ore')]})
recipe('dev_advanced','ability_developer brain_component mat_core_2 node_standard')
recipe('developer_portable','ability_developer energy_unit calc_chip')
recipe('mag_hook','magnetic_coil minecraft:fishing_rod minecraft:iron_ingot')
save(a/'blockstates/dev_advanced.json',json.loads((a/'blockstates/ability_developer.json').read_text()))
save(a/'models/item/dev_advanced.json',json.loads((a/'models/item/ability_developer.json').read_text()))
save(data/'loot_table/blocks/dev_advanced.json',json.loads((data/'loot_table/blocks/ability_developer.json').read_text().replace('ability_developer','dev_advanced')))
lang.update({'block.academycraft_ca.dev_advanced':'Advanced Ability Developer','item.academycraft_ca.developer_portable':'Portable Developer','item.academycraft_ca.mag_hook':'Magnetic Hook'})
save(a/'lang/en_us.json',lang)
