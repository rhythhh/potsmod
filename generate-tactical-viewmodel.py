"""Generate original tactical glove and curved fantasy-knife cosmetic meshes.
No external models, skins, or game textures are used."""
from pathlib import Path
import math, struct, random
import numpy as np
from PIL import Image
BASE=Path(__file__).parent/'src/main/resources/assets/potsmod'
N=lambda v: np.asarray(v,dtype=float)
def unit(v):
 n=np.linalg.norm(v); return v/n if n>1e-10 else N([0,0,1])
# Leather, nylon, seams, green trim, skin, steel, carbon
MAT={'skin':(177,119,84),'skin2':(159,101,70),'black':(58,64,62),'carbon':(68,76,77),
     'rubber':(41,49,49),'green':(49,199,31),'greenlight':(103,221,51),'stitch':(180,188,177),
     'steel':(175,213,231),'blue':(55,149,215),'cyan':(95,203,233),'bladeedge':(201,239,250),
     'ring':(55,69,75),'grip':(22,31,37)}
UV={'skin':0,'skin2':0,'black':1,'carbon':2,'rubber':1,'green':1,'greenlight':1,
    'stitch':3,'steel':3,'blue':3,'cyan':3,'bladeedge':3,'ring':3,'grip':2}
class Mesh:
 def __init__(self): self.data=[]
 def quad(self,points,normals,material,phase=0):
  if isinstance(material,str): color=MAT[material]; tile=UV[material]
  else: color=material; tile=3
  for i,(p,n) in enumerate(zip(points,normals)):
   # Gentle baked front-side sheen plus actual normal lighting; avoid plastic flatness.
   n=unit(N(n)); p=N(p)
   u0=((tile%2)*.5+.02); v0=((tile//2)*.5+.02)
   uv=[(u0,v0),(u0+.46,v0),(u0+.46,v0+.46),(u0,v0+.46)][i]
   shade=.90+.10*max(0,n[2])+.055*math.sin(phase+i*.17)
   vertex_color=color[i] if isinstance(color,list) else color
   rgb=tuple(max(0,min(255,round(c*shade))) for c in vertex_color)
   self.data.append((*p,*n,*uv,*rgb,255))
 def tube(self,centers,rx,rz,mat,segments=14,material_at=None,cap=True):
  segments=min(segments,16); centers=list(map(N,centers)); rays=[]; ns=[]
  for i,p in enumerate(centers):
   tangent=unit(centers[min(i+1,len(centers)-1)]-centers[max(i-1,0)])
   axis=unit(N([1,0,0])-tangent*np.dot(tangent,N([1,0,0])))
   other=unit(np.cross(axis,tangent))
   # axis ~ +X, other ~ +Z for +Y
   if other[2]<0: other=-other
   row=[]; nr=[]
   for j in range(segments):
    a=2*math.pi*j/segments
    row.append(p+axis*rx[i]*math.cos(a)+other*rz[i]*math.sin(a))
    nr.append(unit(axis*math.cos(a)/max(.001,rx[i])+other*math.sin(a)/max(.001,rz[i])))
   rays.append(row); ns.append(nr)
  for i in range(len(rays)-1):
   for j in range(segments):
    k=(j+1)%segments; m=material_at(i,(j+.5)*2*math.pi/segments) if material_at else mat
    self.quad([rays[i][j],rays[i+1][j],rays[i+1][k],rays[i][k]],
              [ns[i][j],ns[i+1][j],ns[i+1][k],ns[i][k]],m,(i*2.7+j*.44))
  if cap:
   for rowidx,d in [(0,-1),(-1,1)]:
    tangent=unit(centers[1]-centers[0] if d<0 else centers[-1]-centers[-2])*d
    for j in range(segments):
     k=(j+1)%segments
     self.quad([centers[rowidx],rays[rowidx][j],rays[rowidx][k],centers[rowidx]],[tangent]*4,mat)
 def line(self,pts,r,mat):
  self.tube(pts,[r]*len(pts),[r]*len(pts),mat,6)
 def ellipsoid(self,center,rad,mat):
  c=N(center); rx,ry,rz=rad
  rings=6; slices=12
  pos=[];norm=[]
  for i in range(rings+1):
   a=math.pi*(i/rings-.5); row=[]; nr=[]
   for j in range(slices):
    b=2*math.pi*j/slices; p=N([math.cos(a)*math.cos(b),math.sin(a),math.cos(a)*math.sin(b)])
    row.append(c+p*N(rad));nr.append(unit(p/N(rad)))
   pos.append(row);norm.append(nr)
  for i in range(rings):
   for j in range(slices):
    k=(j+1)%slices
    self.quad([pos[i][j],pos[i+1][j],pos[i+1][k],pos[i][k]],[norm[i][j],norm[i+1][j],norm[i+1][k],norm[i][k]],mat,i*.6+j*.4)
 def torus(self,center,R,r,mat):
  c=N(center); p=[];ns=[]
  for i in range(24):
   a=i*math.tau/24; radial=N([math.cos(a),math.sin(a),0]); row=[]; nr=[]
   for j in range(8):
    b=j*math.tau/8; n=radial*math.cos(b)+N([0,0,1])*math.sin(b)
    row.append(c+radial*R+n*r);nr.append(n)
   p.append(row);ns.append(nr)
  for i in range(24):
   h=(i+1)%24
   for j in range(8):
    k=(j+1)%8
    self.quad([p[i][j],p[h][j],p[h][k],p[i][k]],[ns[i][j],ns[h][j],ns[h][k],ns[i][k]],mat,i*.3)
 def write(self,path):
  with open(path,'wb') as f:
   f.write(b'PVM1'+struct.pack('>I',len(self.data)))
   for v in self.data:f.write(struct.pack('>8f4B',*v))
  print(path.name,len(self.data)//4,'quads')
def glove(closed):
 m=Mesh()
 # Forearm extends down/offscreen; tapered wrist and subtle skin tone.
 m.tube([(0,-4.2,.22),(0,-3.15,.22),(.015,-2.16,.17),(.015,-1.62,.13),(.015,-1.13,.07),(0,-.7,.015),(0,-.46,0)],
        [.50,.47,.43,.39,.33,.265,.255],[.33,.31,.29,.27,.25,.19,.175],'skin',20)
 # Cuff: black woven band, bright piping, seam.
 for ys,widths,depths,mat in [
   ([-.82,-.77,-.60,-.55],[.31,.33,.32,.28],[.22,.23,.22,.20],'black'),
   ([-.80,-.775,-.755],[.325,.338,.331],[.229,.234,.229],'green'),
   ([-.62,-.60,-.575],[.319,.326,.313],[.222,.228,.222],'greenlight')]:
  m.tube([(0,y,0) for y in ys],widths,depths,mat,20)
 # Palm with varying materials around front, sides and underside.
 def panels(i,a):
  s=math.sin(a)
  if s>.74:return 'black' if i in (0,1,2,3) else 'carbon'
  if s>.12:return 'greenlight' if i in (2,3,4) else 'green'
  if s>-.48:return 'green' if i in (1,2,3,4) else 'black'
  return 'green' if i in (1,2,3) else 'rubber'
 m.tube([(0,-.57,0),(-.012,-.43,0),(0,-.22,.01),(0,.12,.02),(0,.42,.015),(.005,.63,-.015)],
        [.26,.315,.40,.48,.455,.36],[.18,.19,.205,.215,.21,.17],'black',24,panels)
 # Dorsal protective panel, embossed stitching and wrist patch.
 m.ellipsoid((0,.02,.205),(.291,.36,.065),'carbon')
 # Split green padding sweeping along the back of the hand.
 m.ellipsoid((-.32,.10,.176),(.105,.32,.052),'green')
 m.ellipsoid((.32,.10,.176),(.105,.32,.052),'greenlight')
 m.ellipsoid((0,-.33,.192),(.22,.136,.045),'rubber')
 m.line([(-.30,-.24,.19),(-.36,-.04,.205),(-.34,.23,.205),(-.25,.42,.195)],.013,'stitch')
 m.line([(.30,-.24,.19),(.36,-.04,.205),(.34,.23,.205),(.25,.42,.195)],.013,'stitch')
 for x in [-.20,.20]:
  m.line([(x,-.15,.256),(x,.08,.269),(x*.9,.27,.247)],.009,'stitch')
 m.line([(-.19,-.38,.235),(0,-.39,.24),(.19,-.38,.235)],.012,'greenlight')
 # Independent tapered, curled finger segments. Visible dorsal fingers are dark
 # armored fabric, sides and pads vivid green.
 xs=[-.32,-.11,.12,.32]; lengths=[.84,.99,.92,.72]
 for fi,(x,L) in enumerate(zip(xs,lengths)):
  if closed:
   centers=[(x,.42,.025),(x,.63,.015),(x,.80,-.10),(x,.82,-.28),(x,.68,-.40),(x,.49,-.38)]
  else:
   xout=x*1.07
   centers=[(x,.42,.025),(xout,.62,.03),(xout+.035,.73+L*.22,-.035),
            (xout+.045,.75+L*.35,-.145),(xout+.055,.69+L*.40,-.245)]
  r=.122 if fi in (1,2) else .105
  rx=[r,r*.98,r*.93,r*.83,r*.69]+([r*.59] if closed else [])
  rz=[r*.92,r*.92,r*.80,r*.72,r*.62]+([r*.55] if closed else [])
  def finger_color(i,a):
   return 'black' if math.sin(a)>.75 else ('greenlight' if i>=2 else 'green')
  m.tube(centers,rx,rz,'green',14,finger_color)
  m.ellipsoid((x,.56,.154),(r*.80,.122,.056),'carbon')
  for h in (.51,.62):
   m.line([(x-r*.55,h,.175),(x,h-.012,.193),(x+r*.55,h,.175)],.008,'stitch')
 # Thumb, angled toward the palm center. The right glove grips; the left is open.
 thumb=[(-.30,-.09,.025),(-.49,.08,.055),(-.53,.29,.03),
        (-.43,.49,-.10),(-.25,.59,-.19)] if closed else [
        (-.32,-.05,.02),(-.50,.10,.03),(-.65,.31,.015),(-.72,.47,-.04),(-.70,.57,-.105)]
 m.tube(thumb,[.16,.155,.137,.11,.08],[.14,.135,.117,.10,.07],'green',16,lambda i,a:'black' if math.sin(a)>.91 else 'greenlight')
 m.ellipsoid((-.43,.08,.15),(.116,.16,.047),'carbon')
 return m
def knife(m):
 # Reverse grip fantasy blade (purely decorative). The ring is on the
 # inner side of the grip; bow-shaped blade extends out beside the pinky.
 m.torus((-.49,.68,-.23),.163,.057,'ring')
 m.torus((-.49,.68,-.21),.165,.019,'steel')
 # grip running across curled fingertips, textured black oval grip.
 m.tube([(-.37,.68,-.23),(-.26,.68,-.25),(.12,.67,-.25),(.46,.67,-.22),(.62,.67,-.21)],
        [.105,.14,.145,.12,.087],[.105,.12,.12,.105,.086],'grip',16)
 for x in [-.23,-.08,.07,.22,.37]:
  m.ellipsoid((x,.77,-.16),(.055,.016,.018),'ring')
 m.ellipsoid((.52,.68,-.22),(.105,.18,.11),'ring')
 # Curved stylized profile, smooth quadratic samples. Cross-section has
 # a raised cobalt center and bright ice-blue bevel.
 def bez(a,b,c,t):
  return N(a)*(1-t)**2+N(b)*2*t*(1-t)+N(c)*t*t
 rings=18; inner=[]; ridge=[]; outer=[]
 for i in range(rings+1):
  t=i/rings
  # The two curves meet at the hooked tip.
  a=bez((.58,.59,-.22),(1.32,.37,-.23),(1.61,.98,-.22),t)
  b=bez((.60,.79,-.22),(1.10,.88,-.22),(1.61,.98,-.22),t)
  inner.append(a); outer.append(b)
  mid=(a+b)*.5; mid[2]+=.055*math.sin(math.pi*t)**.4; ridge.append(mid)
 for side in (-1,1):
  for i in range(rings):
   for edge in (0,1):
    if edge==0: l=[inner[i],inner[i+1],ridge[i+1],ridge[i]]
    else:l=[ridge[i],ridge[i+1],outer[i+1],outer[i]]
    q=[N(p).copy() for p in l]
    if side==-1:
     for p in q:p[2]=-.44-p[2]
    n=unit(np.cross(q[1]-q[0],q[2]-q[0]));n=n if n[2]*side>0 else -n
    def polished(t,bevel):
     wave=0.5+0.5*math.sin(t*9.5+bevel*2.7)
     return (int(48+55*t+22*wave+bevel*22),int(112+77*t+22*wave+bevel*20),int(179+48*t+11*wave+bevel*12))
    t=i/rings; u=(i+1)/rings
    c=[polished(t,edge),polished(u,edge),polished(u,edge+.35),polished(t,edge+.35)]
    m.quad(q,[n]*4,'bladeedge' if edge==0 and i>15 else c,i*.08)
 # slim full edge, contrasting reflective line
 for i in range(rings):
  a,b=inner[i],inner[i+1]
  m.quad([a+N([0,0,.012]),b+N([0,0,.012]),b-N([0,0,.012]),a-N([0,0,.012])],
         [unit(N([0,-1,0]))]*4,'bladeedge')
for name,closed in [('left',False),('right',True)]:
 mesh=glove(closed)
 if closed:knife(mesh)
 if not closed: # thumb points toward middle of screen
  mesh.data=[(-v[0],v[1],v[2],-v[3],v[4],v[5],*v[6:]) for v in mesh.data]
 mesh.write(BASE/'viewmodels'/f'tactical_{name}.bin')
# Four tiny grayscale material swatches: leather, fabric, carbon weave, metal.
rng=random.Random(8220)
im=Image.new('RGBA',(128,128))
for y in range(128):
 for x in range(128):
  tile=(x//64)+(y//64)*2
  noise=rng.randrange(-8,9)
  if tile==0:v=244+noise//2
  elif tile==1:v=232+noise+(8 if (x+y)%3==0 else -5)
  elif tile==2:v=218+noise+(18 if ((x//3+y//3)%2)==0 else -7)
  else:v=251+noise//3
  v=max(0,min(255,v));im.putpixel((x,y),(v,v,v,255))
im.save(BASE/'textures/viewmodels/tactical_materials.png')
