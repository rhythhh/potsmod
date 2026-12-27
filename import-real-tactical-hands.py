"""Bake the CC BY 4.0 DJMaesen FPS arms, adapted by Operation Steel Tide/IRONLINE,
into the Potsmod cosmetic renderer's static mesh format. Source is a GLB
with two posed meshes (glove and sleeve primitives) and real UV textures."""
import io,json,struct
from pathlib import Path
import numpy as np
from PIL import Image
from scipy.spatial.transform import Rotation
import runpy
_generator = runpy.run_path(str(Path(__file__).parent/"generate-tactical-viewmodel.py"))
Mesh, knife = _generator["Mesh"], _generator["knife"]
D=Path(__file__).parent
BASE=D/'src/main/resources/assets/potsmod'
b=(D/'imported-arms.glb').read_bytes()
length=struct.unpack_from('<I',b,12)[0]
j=json.loads(b[20:20+length]); data=b[28+length:]
def access(idx):
 a=j['accessors'][idx]; v=j['bufferViews'][a['bufferView']]
 dtype={5126:'<f4',5123:'<u2',5125:'<u4'}[a['componentType']]
 d={'VEC3':3,'VEC2':2,'SCALAR':1}[a['type']]
 itemsize=np.dtype(dtype).itemsize
 return np.ndarray((a['count'],d),dtype=dtype,buffer=data,offset=v.get('byteOffset',0)+a.get('byteOffset',0),strides=(v.get('byteStride',d*itemsize),itemsize)).copy()
def getimage(i):
 v=j['bufferViews'][j['images'][i]['bufferView']]
 return Image.open(io.BytesIO(data[v.get('byteOffset',0):v.get('byteOffset',0)+v['byteLength']])).convert('RGB')
albedo=np.asarray(getimage(2),np.float32)/255
normal=np.asarray(getimage(0),np.float32)/127.5-1
ao=np.asarray(getimage(1),np.float32)/255
# Recolor the olive textile islands into the requested neon-green finish;
# retain the cut/seam/crease detail of the artist's actual color/normal maps.
r,g,bl=albedo.transpose(2,0,1)
luma=.2126*r+.7152*g+.0722*bl
olive=np.clip((g-bl-.008)/.038,0,1)*np.clip((g-r+.014)/.023,0,1)
olive*=np.clip((luma-.045)/.045,0,1)
bright=np.clip(luma**.67*1.24,0,.8)
charcoal=np.stack([bright*.80,bright*.86,bright*.88],-1)
green=np.stack([bright*.38,bright*2.35,bright*.26],-1)
tone=charcoal*(1-olive[...,None])+green*olive[...,None]
# Bake gentle physical detail for Minecraft's diffuse entity pipeline.
light=np.clip(normal@np.array([.32,-.28,.9]),.1,1)
tone*= (.81+.28*light)[...,None]
tone*= (.8+.2*ao[...,0])[...,None]
final=Image.fromarray(np.uint8(np.clip(tone,0,1)*255),'RGB').convert('RGBA')
final.save(D/'Real-Glove-Texture.png')
old=Image.open(BASE/'textures/viewmodels/tactical_materials.png').convert('RGBA').resize((1024,1024),Image.Resampling.NEAREST)
atlas=Image.new('RGBA',(2048,1024));atlas.paste(old,(0,0));atlas.paste(final,(1024,0));atlas.save(BASE/'textures/viewmodels/tactical_materials.png')
for side,mi,wi,pa,gr in [('left',0,3,2,1),('right',1,8,7,6)]:
 wp=np.array(j['nodes'][wi]['translation']);pp=np.array(j['nodes'][pa]['translation']);gp=np.array(j['nodes'][gr]['translation'])
 y=(pp-wp)/np.linalg.norm(pp-wp);frame=Rotation.from_quat(j['nodes'][pa]['rotation']).as_matrix()
 z=frame[:,0]*(-1 if side=='right' else 1);z=z-y*np.dot(z,y);z=z/np.linalg.norm(z)
 x=np.cross(y,z);x=x/np.linalg.norm(x);axes=np.column_stack([x,y,z]);scale=.79/np.linalg.norm(pp-wp)
 shift=np.array([0,-.79,0]); grip=(gp-wp)@axes*scale+shift
 # Actual textured glove geometry only; existing camera-anchored renderer
 # supplies forearms that never terminate inside the viewport.
 prim=j['meshes'][mi]['primitives'][1]; a=prim['attributes']
 pos=(access(a['POSITION'])*[-.015,.015,-.015]-wp)@axes*scale+shift
 nor=access(a['NORMAL'])*[-1,1,-1]@axes
 uv=access(a['TEXCOORD_0']).copy();uv[:,0]=np.clip(uv[:,0],0,1)*.5+.5
 uv[:,1]=np.clip(uv[:,1],0,1)
 triangles=access(prim['indices']).reshape(-1,3)
 mesh=Mesh()
 for tri in triangles:
  for i in [*tri,tri[0]]:
   mesh.data.append((*pos[i],*nor[i],*uv[i],255,255,255,255))
 if side=='right':
  cosmetic=Mesh();knife(cosmetic)
  # Maintain the ring/blue blade, positioned across the pre-made fist grip.
  offset=grip-np.array([.10,.68,-.23])
  for v in cosmetic.data:
   p=np.array(v[:3])+offset
   mesh.data.append((*p,*v[3:6],v[6]*.5,v[7],*v[8:]))
 mesh.write(BASE/'viewmodels'/f'tactical_{side}.bin')
 print(side,'actual triangles',len(triangles),'positions',pos.min(0),pos.max(0),'grip',grip)
