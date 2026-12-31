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
def cylinder(m,material,center,radius,depth,axis=1,steps=24,r2=None):
    def p(i,side,r):
        t=2*pi*i/steps
        v=list(center)
        v[axis]+=side*depth*.5
        v[(axis+1)%3]+=r*cos(t)
        v[(axis+2)%3]+=r*sin(t)
        return tuple(v)
    if r2==None:r2=radius
    for i in range(steps):
        a,b,c,d=p(i,-1,radius),p(i+1,-1,radius),p(i+1,1,r2),p(i,1,r2)
        m.face(material,a,b,c,d)
        # non-degenerate quad caps, one radial strip per pair of points
    for side,r in ((-1,radius),(1,r2)):
        for i in range(steps//2-1):
            q=[p(i,side,r),p(i+1,side,r),p(steps-2-i,side,r),p(steps-1-i,side,r)]
            m.face(material,*(q if side==1 else q[::-1]))

# Each section has a matching world-space hitbox. Compose the inventory model from the same parts.
def clinic(advanced):
    key='dev_advanced' if advanced else 'ability_developer'
    accent='gold' if advanced else 'aqua'
    panel='silver' if advanced else 'enamel'
    kit=Obj();states={}
    for part,length,h in [('foot',0,0),('head',1,0),('back',2,0),('console',0,1),('couch',1,1),('column',2,1),('lamp',1,2),('crown',2,2)]:
        m=Obj(); box=m.box
        def plate(mat,y,Y,z,Z,half):
            box(mat,.5-half,y,z,.5+half,Y,Z)
        def side(mat,x,X,y,Y,z,Z):
            box(mat,x,y,z,X,Y,Z);box(mat,1-X,y,z,1-x,Y,Z)
        if h==0:
            plate('inset',0,.11,.025,.975,.41)
            plate('silver',.11,.18,.012,.988,.477)
            plate('graphite',.18,.475,0,1,.45)
            side('inset',.026,.057,.224,.395,.06,.94)
            for i in range(13):
                side('rail' if i%4 else accent,.01,.032,.25,.371,.093+i*.064,.126+i*.064)
            plate('inset',.475,.51,0,1,.486)
            side('ice',.009,.034,.492,.516,.02,.98)
            plate(panel,.515,.62,.004,.996,.495)
            plate('graphite',.62,.679,0,1,.413)
            if length<2:
                for i in range(6):
                    plate('pad',.677,.75,.009+i/6,.157+i/6,.343)
                side('silver',.072,.133,.66,.765,.021,.979)
                side('inset',.062,.148,.764,.793,.018,.98)
                side(accent,.070,.133,.793,.805,.024,.974)
                for z in [.174,.813]:
                    cylinder(m,'rail',(.5,.618,z),.105,.99,0)
                    cylinder(m,'inset',(.5,.618,z),.079,.994,0)
                    cylinder(m,'ice',(.5,.618,z),.04,.998,0)
            if length==0:
                plate('graphite',.78,.92,.59,.908,.39)
                side(panel,.03,.122,.79,1,.61,.926)
                plate('inset',.92,.937,.632,.91,.34)
                for i in range(4):plate(accent,.937,.942,.658+.054*i,.68+.054*i,.267)
            if length==1:
                side(panel,.025,.139,.77,1,.032,.71)
                plate('inset',.75,1,.03,.465,.386)
                for i in range(4):plate('pad',.75,.812+.06*i,.45-.11*i,.55-.11*i,.33)
            if length==2:
                plate('graphite',.62,1,0,1,.453)
                side(panel,.005,.092,.62,1,.02,.915)
                side('ice',.002,.026,.684,.958,.749,.817)
        if part=='console':
            side('silver',.032,.125,0,.207,.632,.921)
            plate('graphite',.144,.271,.591,.983,.488)
            plate('inset',.271,.289,.616,.96,.459)
            plate('canopy',.289,.298,.639,.944,.302)
            for i in range(12):
                box('ice',.22+i*.046,.298,.72,.247+i*.046,.303,.747+.05*sin(i*1.3))
            for x in [.116,.884]:
                cylinder(m,'silver',(x,.315,.81),.054,.05)
                cylinder(m,accent,(x,.342,.81),.035,.012)
        if part=='couch':
            side(panel,.025,.139,0,.146,.032,.71)
            side('inset',.026,.14,.146,.177,.044,.681)
            side('ice',.05,.092,.177,.19,.082,.643)
            side('graphite',.025,.131,.14,.948,.002,.117)
            side('silver',.031,.125,.28,.892,.116,.143)
            for i in range(6):
                plate('pad',i*.113,.125+i*.113,.006,.399-.058*i,.324)
            for x in [.079,.921]:
                cylinder(m,'inset',(x,.65,.153),.071,.04,2)
                cylinder(m,accent,(x,.65,.177),.054,.017,2)
        if part=='column':
            plate('graphite',0,1,0,.895,.46)
            side(panel,.006,.095,0,1,.019,.368)
            side(panel,.005,.13,0,.993,.759,.984)
            plate('inset',0,.84,.883,.973,.341)
            plate('silver',.06,.812,.973,.985,.304)
            plate('pad',.135,.66,.985,.997,.255)
            for x in [.045,.955]:
                cylinder(m,'inset',(x,.542,.531),.179,.079,0)
                cylinder(m,'silver',(x,.542,.531),.143,.09,0)
                cylinder(m,'canopy',(x,.542,.531),.118,.094,0)
                cylinder(m,'ice',(x,.542,.531),.084,.099,0)
            for i in range(6):plate('silver',.1+i*.12,.13+i*.12,0,.022,.343)
        if part=='crown':
            plate('graphite',0,.776,.017,.915,.46)
            side(panel,.009,.12,0,.758,.03,.895)
            plate(panel,.775,.884,.022,.981,.443)
            plate('silver',.885,.92,.072,.914,.37)
            plate('graphite',.507,.755,.893,1,.423)
            side('inset',.002,.022,.15,.681,.208,.718)
            for j in range(6):side(accent,.001,.016,.193+j*.081,.219+j*.081,.283,.664)
        if part=='lamp':
            plate('graphite',.507,.755,0,.939,.423)
            plate(panel,.755,.874,.012,.887,.452)
            plate('inset',.466,.506,.039,.894,.365)
            for i in range(8):plate('ice',.449,.466,.07+i*.1,.133+i*.1,.303)
            side('silver',.005,.071,.536,.81,.006,.854)
            side(accent,.001,.014,.615,.667,.065,.785)
            plate('canopy',.539,.713,.934,.965,.379)
            for i in range(3):plate('ice',.579+.044*i,.602+.044*i,.964,.978,.22-.033*i)
        model=key+('' if part=='foot' else '_'+part)
        m.dump(model)
        for i,f in enumerate(('north','east','south','west')):
            states['facing='+f+',part='+part]={'model':'academycraft_ca:block/'+model,'y':90*i}
        points=list(m.vertices)
        for mat,faces in m.groups.items():
            for face in faces:
                verts=[points[int(token.split('/')[0])-1] for token in face.split()[1:]]
                kit.face(mat,*[(x,y+h-1,z+1-length) for x,y,z in verts])
    save(a/'blockstates'/(key+'.json'),{'variants':states})
    kit.dump(key+'_kit')
    item=json.loads((mesh/(key+'_kit.json')).read_text())
    item['display']={'gui':{'rotation':[22,131,0],'scale':[.31]*3},'ground':{'scale':[.18]*3},
        'firstperson_righthand':{'rotation':[18,65,0],'scale':[.22]*3},'thirdperson_righthand':{'rotation':[0,90,0],'scale':[.2]*3}}
    save(a/'models/item'/(key+'.json'),item)
for adv in (False,True):clinic(adv)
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
    def drum(material,r,y,h,axis=1,x=.5,z=.5):
        cylinder(m,material,(x,y,z),r,h,axis)
    def base():
        box('graphite',.036,0,.036,.964,.108,.964)
        box('silver',.015,.108,.015,.985,.158,.985)
        box('inset',.08,.158,.08,.92,.189,.92)
    def display(z=.978,y=.23):
        m.face(name,(.248,y+.504,z),(.248,y,z),(.752,y,z),(.752,y+.504,z))
    if name=='machine_frame':
        for x in (0,.89):
            for z in (0,.89):box('silver',x,0,z,x+.11,1,z+.11)
        for y in (0,.87):
            for x in (.008,.89):
                box('graphite',x,y,.104,x+.099,y+.13,.896)
                box('rail',.104,y,x,.896,y+.13,x+.099)
    elif name=='solar_gen':
        base(); drum('pad',.27,.41,.45);drum('silver',.32,.48,.127)
        box('graphite',0,.631,0,1,.719,1)
        for x in range(8):
            for z in range(8):
                box('canopy',.012+x*.123,.719,.012+z*.123,.129+x*.123,.741,.129+z*.123)
            box('silver',.011+x*.123,.74,0,.014+x*.123,.745,1)
    elif name.startswith('windgen'):
        if name.endswith('base'):
            base()
            cylinder(m,'enamel',(.5,.47,.5),.45,.58,1,r2=.25)
            drum('graphite',.25,.863,.269);drum('aqua',.262,.783,.033)
        if name.endswith('pillar'):
            drum('silver',.163,.5,1)
            for y in (.063,.931):
                drum('graphite',.204,y,.117);drum('rail',.209,y,.051)
        if name.endswith('main'):
            drum('rail',.196,.19,.38);drum('enamel',.26,.5,.602,2)
            for blade in range(3):
                t=2*pi*blade/3
                pts=[(.5+r*cos(t)-s*sin(t),.5+r*sin(t)) for r,s in [(.057,-.032),(.47,-.02),(.429,.055),(.139,.102)]]
                m.face('enamel',*[(x,y,.844) for x,y in pts])
                m.face('silver',*[(x,y,.822) for x,y in reversed(pts)])
                m.face('silver',*[(x,y,.17) for x,y in reversed(pts)])
                m.face('silver',*[(x,y,.171) for x,y in pts])
            drum('graphite',.113,.5,.18,2,z=.18);drum('aqua',.081,.5,.058,2,z=.073)
            drum('graphite',.113,.5,.18,2,z=.821);drum('aqua',.081,.5,.058,2,z=.927)
    elif name.startswith('node_') or name in ('matrix','ability_interferer','imag_fusor','phase_gen'):
        base()
        n={'matrix':6,'node_basic':2,'node_standard':3,'node_advanced':4,'phase_gen':5,'imag_fusor':4,'ability_interferer':3}[name]
        mat={'node_basic':'silver','node_standard':'aqua','node_advanced':'gold','matrix':'ice','phase_gen':'gold','imag_fusor':'rail','ability_interferer':'gold'}[name]
        drum('inset',.259,.51,.65)
        for i2 in range(n):
            y=.232+i2*.55/n
            drum('rail',.3,y,.049);drum(mat,.304,y+.033,.017)
        for j in range(n):
            t=pi*j*2/n
            x=.5+.392*cos(t);z=.5+.392*sin(t)
            drum('graphite',.086,.517,.702,1,x,z);drum(mat,.089,.755,.04,1,x,z);drum('enamel',.073,.862,.089,1,x,z)
        drum('silver',.356,.826,.113);drum('graphite',.312,.907,.06)
        drum(mat,.241,.946,.023);drum('canopy',.202,.969,.027)
        if name in ('phase_gen','imag_fusor','matrix'):
            box('graphite',.213,.24,.847,.787,.828,.952)
            display(.955,.28)
            box('graphite',.213,.244,.048,.787,.823,.129)
            m.face(name,(.752,.784,.044),(.752,.28,.044),(.248,.28,.044),(.248,.784,.044))
    else:
        base()
        box('graphite',.046,.18,.052,.954,.91,.931)
        box('silver',.025,.895,.031,.975,.966,.97)
        box('inset',.18,.185,.927,.82,.859,.966)
        display()
        box('inset',.18,.185,.023,.82,.859,.063)
        m.face(name,(.752,.734,.018),(.752,.23,.018),(.248,.23,.018),(.248,.734,.018))
        for x in (.014,.881):
            box('enamel',x,.18,.067,x+.108,.894,.936)
        for j in range(6):
            for x in (.011,.935):box('rail',x,.264+j*.093,.186,x+.052,.296+j*.093,.746)
        if name=='metal_former':
            for z in (.193,.389,.585,.781):drum('silver',.068,.975,.82,0,z=z)
            for x in (.135,.81):box('gold',x,.202,.923,x+.056,.817,.978)
        elif name=='cat_engine':
            for x in (.25,.75):drum('gold',.128,.965,.06,1,x)
            for x in (.18,.711):box('aqua',x,.804,.968,x+.107,.832,.982)
        else:
            drum('inset',.264,.967,.041);drum('gold' if name.endswith('input') else 'ice',.192,.991,.017)
    m.dump(name)
    with (mesh/'ca.mtl').open('a') as out:out.write('newmtl '+name+'\nKa 0 0 0\nKd 1 1 1\nmap_Kd academycraft_ca:block/'+name+'\n\n')
    path=a/'models/item'/(name+'.json')
    model=json.loads((mesh/(name+'.json')).read_text())
    model['display']={'gui':{'rotation':[27,44,0],'scale':[.64]*3},'firstperson_righthand':{'rotation':[0,45,0],'scale':[.42]*3},'thirdperson_righthand':{'scale':[.36]*3}}
    save(path,model)
for i,n in enumerate(ids('materials')):
    lang['item.academycraft_ca.'+n]=('Induction Factor / '+label(n[7:]).replace('Vecmanip','Vector Manipulator') if n.startswith('factor_') else label(n))
    im=Image.new('RGBA',(128,128));d=ImageDraw.Draw(im)
    c=['#7dadde','#42d4fb','#a592f2','#439aec','#52e1c3','#d69665'][i%6]
    if n.startswith('factor_'):
        c=['#52d6ff','#4df19d','#ae8aff','#ff8b56'][i]
        d.rounded_rectangle((38,19,90,119),19,'#102638','#a7c4cd',4)
        d.rounded_rectangle((45,43,82,106),12,c,'#e1fdff',2)
        for k in range(7):
            d.ellipse((49+int(sin(k*1.3)*8)+10,49+k*7,54+int(sin(k*1.3)*8)+10,53+k*7),'#efffff')
        d.rounded_rectangle((33,5,95,30),6,'#243a51','#aac7da',3)
        d.rectangle((38,12,90,18),c)
        d.line((42,36,42,87),'white',3)
    elif n in ('developer_portable','energy_unit','terminal_installer','frequency_transmitter','tutorial','portable_terminal'):
        d.rounded_rectangle((20,6,108,122),15,'#152538','#b1d1df',5)
        d.rounded_rectangle((28,16,100,104),6,'#0c1a2a','#305279',3)
        d.ellipse((58,108,70,116),'#49c2f0')
        d.arc((36,25,92,80),31,321,c,5);d.arc((44,33,84,72),120,380,'#45cdff',3)
        d.polygon([(66,36),(51,56),(64,56),(60,71),(77,49),(66,49)],'#ccecff')
        d.text((64,90),{'developer_portable':'AIM','energy_unit':'RF','tutorial':'GUIDE','frequency_transmitter':'LINK'}.get(n,'OS'),c,font(17),anchor='mm')
    elif n in ('mag_hook','magnetic_coil','windgen_fan','mat_core_0','mat_core_1','mat_core_2'):
        if n=='mag_hook':
            d.arc((10,11,108,109),340,220,'#cedae3',14);d.line((106,47,107,9),'#91b2e3',12);d.line((19,23,5,53),'#92ceff',9)
        elif n=='windgen_fan':
            for t in [0,2*pi/3,4*pi/3]:
                d.polygon([(64+x*cos(t)-y*sin(t),64+x*sin(t)+y*cos(t)) for x,y in [(7,0),(59,-7),(59,3),(22,17)]],'#d3e0ed','#5870a9',3)
            d.ellipse((49,49,79,79),'#24506a',c,4)
        else:
            for y in range(84,18,-9):
                d.ellipse((13,y,115,y+38),'#152336','#c68246' if n=='magnetic_coil' else c,6)
                d.arc((17,y+4,111,y+35),10,110,'#ffe0bb',2)
            d.ellipse((36,34,92,53),'#142435','#73869c',3)
    elif n in ('matter_unit','matter_phase'):
        d.rounded_rectangle((25,15,103,115),23,'#202837','#cbd6e7',5)
        d.rounded_rectangle((39,22,89,106),14,'#56e3c7' if n=='matter_phase' else '#324659','#91ccff',4)
        for y in (11,91):d.rounded_rectangle((18,y,110,y+24),6,'#4d5a6a','#c6dcea',4)
        for x in (33,53,73):d.rectangle((x,18,x+10,27),'#5bbfea')
    elif n.startswith('app_') or n=='media_item':
        d.rounded_rectangle((11,10,116,116),24,'#0e1c32',c,4)
        if 'skill' in n:
            d.line([(37,36),(64,62),(92,36)],c,7);d.line((64,62,64,94),c,7)
            for x,y in [(37,36),(64,62),(92,36),(64,94)]:d.ellipse((x-7,y-7,x+7,y+7),'#d7f8ff')
        elif 'freq' in n:
            for r in (18,34,49):d.arc((64-r,77-r,64+r,77+r),225,315,c,6)
            d.ellipse((57,74,71,88),'white')
        else:
            d.ellipse((30,29,98,98),'#1d4357',c,4);d.polygon([(54,45),(54,83),(84,64)],'#9adeff')
    elif n=='needle':
        d.line((12,114,94,32),'#c8e7ff',6);d.line((80,46,111,15),'#93addf',14);d.line((95,13,113,31),'white',5)
    elif n in ('silbarn','logo'):
        d.ellipse((7,7,120,120),'#101c32','#849ebb',5)
        d.ellipse((21,21,106,106),'#204563',c,4)
        d.polygon([(26,83),(58,35),(76,35),(44,83)],'#c3ebff')
        d.polygon([(51,83),(73,49),(94,83)],'#8affee')
    elif 'crystal' in n or 'piece' in n:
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
        for angle in range(0,360,90):
            d.arc((44,42,84,83),angle+i*42,angle+48,'#c6ebff',5)
        d.polygon([(64,51),(74,62),(64,74),(54,62)],c)
    im.save(a/'textures/item'/(n+'.png'))
    save(a/'models/item'/(n+'.json'),{'parent':'minecraft:item/generated','textures':{'layer0':ns+'item/'+n}})
save(a/'lang/en_us.json',lang)
save(root/'data/minecraft/tags/block/mineable/pickaxe.json',{'replace':False,'values':[ns+n for n in ids('kinds')+['ability_developer','dev_advanced']]})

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
save(data/'loot_table/blocks/dev_advanced.json',json.loads((data/'loot_table/blocks/ability_developer.json').read_text().replace('ability_developer','dev_advanced')))
lang.update({'block.academycraft_ca.dev_advanced':'Advanced Ability Developer','item.academycraft_ca.developer_portable':'Portable Developer','item.academycraft_ca.mag_hook':'Magnetic Hook'})
save(a/'lang/en_us.json',lang)
recipe('needle','minecraft:iron_nugget minecraft:iron_ingot',3)
recipe('tutorial','minecraft:book minecraft:redstone')
recipe('terminal_installer','data_chip calc_chip minecraft:glass_pane')
recipe('app_skill_tree','data_chip minecraft:experience_bottle')
recipe('app_media_player','data_chip minecraft:note_block')
recipe('app_freq_transmitter','data_chip magnetic_coil')
recipe('frequency_transmitter','magnetic_coil wafer data_chip')
recipe('media_item','wafer minecraft:note_block')
recipe('logo','minecraft:paper minecraft:light_blue_dye')
recipe('matter_phase','matter_unit imag_phase')
lang['key.academycraft_ca.terminal']='Academy Terminal'
lang['item.academycraft_ca.matter_phase']='Matter Unit / Phase Liquid'
save(a/'lang/en_us.json',lang)

# Modern criteria and original advancement IDs. Server milestones use the impossible trigger.
badges={
'root':('AcademyCraft','Begin your research.','tutorial',None),
'getting_factor':('Induction Factor','Find an Induction Factor.','factor_electromaster','root'),
'ac_developer':('Development lab','Obtain an Ability Developer.','ability_developer','root'),
'dev_category':('Awakening','Develop a class.','brain_component','ac_developer'),
'convert_category':('Neural reset','Change class at an Advanced Developer.','magnetic_coil','dev_category'),
'ac_learning_skill':('First lesson','Learn a skill at a Developer.','developer_portable','dev_category'),
'ac_level_3':('Level 3','Reach class level 3.','crystal_normal','ac_learning_skill'),
'ac_level_5':('Level 5','Reach class level 5.','crystal_pure','ac_level_3'),
'ac_exp_full':('Full potential','Reach the class XP cap.','railgun_coin','ac_level_5'),
'ac_overload':('Circuit breaker','Overload your field.','calc_chip','dev_category'),
'ac_matrix':('Wireless grid','Craft a Matrix.','matrix','ac_node'),
'ac_node':('First contact','Obtain a wireless node.','node_basic','root'),
'getting_phase':('Containment','Collect phase matter.','matter_phase','root'),
'phase_generator':('Phase power','Build a Phase Generator.','phase_gen','getting_phase'),
'terminal_installed':('Connected','Install the Academy Terminal.','terminal_installer','root'),
'open_misaka_cloud':('Misaka Cloud','Open the Academy field guide.','tutorial','root')}
for key,(title,desc,icon,parent) in badges.items():
    disp={'icon':{'id':ns+icon},'title':{'text':title},'description':{'text':desc},'frame':'challenge' if key in ('ac_level_5','ac_exp_full') else 'task','announce_to_chat':False,'show_toast':bool(parent)}
    rule={'trigger':'minecraft:impossible'}
    if key in ('ac_developer','ac_matrix','ac_node','getting_factor','phase_generator','root'):
        match={'ac_node':['node_basic','node_standard','node_advanced'],'getting_factor':ids('materials')[:4],
            'ac_developer':['ability_developer','dev_advanced','developer_portable'],'root':['tutorial','imagsil_ore','imag_silicon_piece','ability_developer','developer_portable','dev_advanced','terminal_installer','crystal_low']}.get(key,[icon])
        rule={'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':[ns+k for k in match]}]}}
    adv={'display':disp,'criteria':{'complete':rule}}
    if parent:adv['parent']=ns+parent
    else:disp['background']='minecraft:textures/gui/advancements/backgrounds/stone.png'
    save(data/'advancement'/(key+'.json'),adv)
# The original sealed phase block is still valid. New liquid has a bucket and tank capability.
save(a/'blockstates/phase_liquid.json',{'variants':{'':{'model':ns+'block/phase_liquid'}}})
save(mesh/'phase_liquid.json',{'textures':{'particle':ns+'block/phase_still'}})
for name,size in [('phase_still',32),('phase_flow',64)]:
    y,x=np.mgrid[:size,:size]
    frames=[]
    for j in range(24):
        t=2*pi*j/24
        u=2*pi*x/size
        v=2*pi*y/size+(t if size==64 else 0)
        wave=np.sin(3*u+np.cos(2*v+t)+t)+np.cos(5*v+np.sin(3*u-t))+np.sin(u*4+v*3+t)
        val=178+wave*20+48*np.power(np.maximum(0,1-abs(wave)*1.9),2)
        frames.append(np.stack([val,val,val,np.full_like(val,214)],axis=-1))
    texture('block/'+name,np.concatenate(frames,0))
    save(a/('textures/block/'+name+'.png.mcmeta'),{'animation':{'frametime':2,'interpolate':True}})
save(a/'models/item/phase_bucket.json',{'parent':'minecraft:item/generated','textures':{'layer0':ns+'item/phase_bucket'}})
im=Image.new('RGBA',(128,128));d=ImageDraw.Draw(im)
d.polygon([(9,28),(119,28),(104,112),(77,124),(45,124),(24,112)],'#517088','#c8edf8',4)
d.polygon([(27,48),(67,62),(59,117),(36,109)],'#94aeb9')
d.ellipse((8,12,119,55),'#43cfda','#b4d5e5',5)
d.arc((22,19,91,45),140,256,'#f0ffff',5)
d.line((29,54,27,70,64,97,102,70,103,53),'#173148',4)
im.save(a/'textures/item/phase_bucket.png')
lang.update({'fluid_type.academycraft_ca.phase_liquid':'Imaginary Phase Liquid','item.academycraft_ca.phase_bucket':'Phase Liquid Bucket','block.academycraft_ca.phase_liquid':'Imaginary Phase Liquid'})
save(a/'lang/en_us.json',lang)
recipe('phase_bucket','minecraft:bucket imag_phase')
