#version 330
#extension GL_ARB_separate_shader_objects : require

// Made by tools/gen/star_map.py, do not change it here.
#include <minecraft:globals.glsl>

layout(location = 0) in vec2 q;
layout(location = 1) flat in vec4 own;
layout(location = 2) flat in vec3 sun;
layout(location = 3) flat in uvec4 a;
layout(location = 4) flat in uvec4 b;
layout(location = 5) flat in uvec4 c;
layout(location = 6) flat in uvec4 d;
layout(location = 7) flat in uvec4 e;
layout(location = 8) flat in vec4 f;
layout(location = 9) flat in vec4 g;
layout(location = 10) flat in vec4 h;

layout(location = 0) out vec4 o;

float uR, uRot, uA, uT, uSeed, uSea, uCrater, uBands, uRing, uTip, uEgg, uLump, uGhost, uAir, uCaps, uPole, uHeart, uStreak, uCrackle, uBlot, uSpots, uSpot, uAlien, uHuge, uCrack, uBump;
vec3 uL, uP[6], uAirC, uCrackC, uSpotC, uCapC, uBlotC, uPoleC, uHeartC, uRingC[3], uGlow, uCrkC;
vec2 uSpotAt;
int uKind, uN;

vec3 rgb(uint v) {
    return vec3(float(v >> 16 & 255u), float(v >> 8 & 255u), float(v & 255u)) / 255.0;
}

uint h3(ivec3 p,int s){uint h=uint(p.x)*374761393u^uint(p.y)*668265263u^uint(p.z)*1274126177u^uint(s)*1103515245u;h=(h^(h>>13))*1274126177u;return h^(h>>16);}
float hf(ivec3 p,int s){return float(h3(p,s)>>8)/16777216.;}
float gr(ivec3 i,vec3 f,int s){uint h=h3(i,s);vec3 g=vec3(float(h&1023u),float((h>>10)&1023u),float((h>>20)&1023u))/511.5-1.;return dot(g,f);}
float ns(vec3 x,int s){ivec3 i=ivec3(floor(x));vec3 f=fract(x),u=f*f*f*(f*(f*6.-15.)+10.);
#define GR(a,b,c) gr(i+ivec3(a,b,c),f-vec3(a,b,c),s)
 return clamp(.5+.78*mix(mix(mix(GR(0,0,0),GR(1,0,0),u.x),mix(GR(0,1,0),GR(1,1,0),u.x),u.y),mix(mix(GR(0,0,1),GR(1,0,1),u.x),mix(GR(0,1,1),GR(1,1,1),u.x),u.y),u.z),0.,1.);}
float oct;
float fbm(vec3 p,int s,float n){float v=0.,a=.5,t=0.;for(int i=0;i<8;i++){if(float(i)>=n)break;float k=min(1.,n-float(i));v+=a*k*ns(p,s+i);t+=a*k;a*=.52;p=p*2.03+1.7;}return v/t;}
vec3 ramp(float t){t=clamp(t,0.,1.)*float(uN-1);int i=int(min(floor(t),float(uN-2)));return mix(uP[i],uP[i+1],smoothstep(0.,1.,t-float(i)));}
// 一层坑：返回高度和明暗（坑底暗、坑沿亮）
vec2 craters(vec3 p,float f,int s,float many){vec3 x=p*f;ivec3 c=ivec3(floor(x));float h=0.,b=0.;
 for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)for(int k=-1;k<=1;k++){ivec3 g=c+ivec3(i,j,k);if(hf(g,s)>many)continue;vec3 e=vec3(g)+.5+.55*(vec3(hf(g,s+1),hf(g,s+2),hf(g,s+3))-.5);float r=.16+.34*pow(hf(g,s+4),2.2);e=normalize(e)*f;float d=length(x-e)/r;if(d>1.9)continue;
  float bowl=smoothstep(1.,.15,d),rim=exp(-pow((d-1.)/.2,2.)),out_=smoothstep(1.9,1.,d)*step(1.,d);h+=r/f*(-1.05*bowl+.42*rim+.1*out_);b+=-.16*bowl*smoothstep(0.,.8,1.-d)+.09*rim+.05*out_;}
 return vec2(h,b);}
float warp(vec3 p,int s,float n){vec3 w=vec3(fbm(p*1.3+3.,s+11,3.),fbm(p*1.3+9.,s+12,3.),fbm(p*1.3+17.,s+13,3.))-.5;return fbm(p+w*1.4,s,n);}
float ridge(vec3 p,int s,float n){return abs(fbm(p,s,n)-.5);}
int S;
// 地表：rgb 颜色，a 高度。glow 自己发光，wet 水面
vec4 land(vec3 p,out vec3 glow,out float wet){glow=vec3(0);wet=0.;vec3 c;float h=0.;
 if(uKind==2){ // 气态：一条条带子被风吹弯
  vec3 f=p*vec3(2.,5.,2.);vec3 w=vec3(fbm(f+uT*.01,S,4.),fbm(f.zyx+5.,S+4,4.),0)-.5;float y=p.y+.055*w.x+.02*(fbm(p*vec3(9.,26.,9.)+w*3.,S+8,min(oct,5.))-.5),bn=uBands*1.15;float a=ns(vec3(0.,y*bn,3.),S+2),b=ns(vec3(4.,y*bn*3.1,8.),S+3),d=fbm(vec3(p.x*6.+w.x*5.,y*34.,p.z*6.+w.y*5.),S+6,min(oct,6.));
  float v=a*.72+b*.26+(d-.5)*.38;c=ramp((v-.5)*2.1+.5);c*=.9+.2*d;
  if(uSpot>0.){float lo=atan(p.x,p.z)/6.2832,dx=(fract(lo-uSpotAt.y+.5)-.5)*6.2832*sqrt(max(0.,1.-p.y*p.y)),dy=p.y-uSpotAt.x;float e=length(vec2(dx*2.5,dy*5.4)+.25*(w.xy));float sw=.5+.5*sin(e*16.-atan(dy*5.4,dx*2.5)*2.);c=mix(c,mix(uP[4%uN],uP[uN-1],.5),smoothstep(1.,.62,e)*.55);c=mix(c,uSpotC*(.82+.3*sw),smoothstep(.66,.5,e));}
  return vec4(c,0.);}
 if(uKind==3){vec3 w=vec3(fbm(p*1.7,S,4.),fbm(p*1.7+8.,S+3,4.),0)-.5;float v=fbm(vec3(p.x*1.5,p.y*4.6+abs(p.x)*1.6,p.z*1.5)+w*2.3,S+5,oct);c=ramp((v-.5)*2.5+.5);return vec4(c,0.);}
 if(uKind==4){float n=warp(p*1.45+2.,S,oct),lat=abs(p.y),ice=smoothstep(.83,.9,lat+(n-.5)*.35);
  if(uAlien>0.){float day=p.x+.2*(n-.5);vec3 a=mix(vec3(.55,.27,.15),vec3(.88,.62,.40),smoothstep(.4,.62,n)),g=mix(vec3(.10,.24,.38),mix(vec3(.25,.10,.20),vec3(.56,.24,.30),smoothstep(.52,.64,n)),smoothstep(.49,.505,n)),i=mix(vec3(.55,.68,.78),vec3(.92,.96,.98),n);c=mix(g,a,smoothstep(.22,.42,day));c=mix(i,c,smoothstep(-.34,-.2,day));wet=(1.-smoothstep(.49,.505,n))*smoothstep(.42,.22,day)*smoothstep(-.34,-.2,day);h=max(0.,n-.5)*.16;}
  else{float sea=.515,d=n-sea,dry=fbm(p*2.6+30.,S+21,4.);vec3 low=mix(vec3(.13,.33,.11),vec3(.66,.55,.32),smoothstep(.45,.62,dry+.16*(1.-smoothstep(.15,.5,lat))*smoothstep(.02,.2,lat)));vec3 g=mix(low,vec3(.36,.30,.20),smoothstep(.03,.1,d));g=mix(g,vec3(.5,.47,.42),smoothstep(.1,.17,d));g=mix(g,vec3(.35,.38,.26),smoothstep(.5,.75,lat));
   vec3 w=mix(vec3(.015,.06,.19),vec3(.05,.27,.42),smoothstep(-.1,-.005,d));c=mix(w,g,smoothstep(-.002,.004,d));c=mix(c,vec3(.93,.96,.98),ice);wet=(1.-smoothstep(-.002,.004,d))*(1.-ice);h=max(0.,d)*.22+ice*.01;
   glow=vec3(1.,.66,.3)*smoothstep(.66,.8,ns(p*30.,S+60))*smoothstep(.45,.6,ns(p*7.,S+61))*smoothstep(0.,.01,d)*(1.-smoothstep(.07,.1,d))*(1.-ice);}
  return vec4(c,h);}
 if(uKind==5){float n=warp(p*2.,S,oct),e=p.x+(n-.5)*.75,dk=smoothstep(-.02,.1,e)*smoothstep(.86,.72,abs(p.y)+(n-.5)*.2);vec2 k=craters(p,3.,S+30,.6)+craters(p,7.,S+40,.5)*.8;c=mix(mix(uP[2],uP[3],smoothstep(.3,.6,n)),mix(uP[0],uP[1],n),dk)+k.y*.5;h=k.x+.07*exp(-pow(p.y/.018,2.))+.02*n;return vec4(c,h);}
 // 岩石和冰
 float n=warp(p*1.9,S,oct),fine=fbm(p*9.,S+5,min(oct,5.));float v=(n-.5)*2.+.5+(fine-.5)*.34;float sea=0.;if(uSea>0.){sea=smoothstep(.5,.58,warp(p*1.05+4.,S+3,oct));v-=.62*sea;}
 vec2 k=vec2(0);if(uCrater>0.){float m=clamp(uCrater/46.,.08,1.);k+=craters(p,2.1,S+30,m*.5*(1.-.7*sea));k+=craters(p,4.7,S+36,m*.5*(1.-.6*sea))*vec2(1.,.9);if(oct>4.)k+=craters(p,10.5,S+42,(.1+m*.34)*(1.-.5*sea))*vec2(1.,.7);if(oct>5.6)k+=craters(p,23.,S+48,(.12+m*.3)*(1.-.4*sea))*vec2(1.,.5);}
 if(uHuge>0.){float d=length(p-normalize(vec3(.5,.1,.86)))/.42;k.x+=.42*(-.3*smoothstep(1.,.2,d)+.16*exp(-pow((d-1.)/.13,2.))+.2*exp(-pow(d/.16,2.)));k.y+=-.1*smoothstep(1.,.3,d);}
 v+=k.y*1.5;c=ramp(v);h=k.x+.035*n+.014*fine;
 if(uKind==1&&uCrack>0.){float w=ridge(p*2.3,S+20,5.),w2=ridge(p.zxy*3.3+4.,S+31,4.),w3=ridge(p.yzx*6.5+4.,S+33,3.);float l=max(smoothstep(.017,.004,w),max(smoothstep(.012,.002,w2)*.85,smoothstep(.012,.002,w3)*.45));c=mix(c,uCrackC,l*.72);h-=l*.012;}
 if(uCrackle>0.){float w=ridge(p*2.7,S+22,5.),l=smoothstep(.03,.0,w);c=mix(c,c*.4,smoothstep(.06,.02,w));glow=uCrkC*l*(.75+.25*sin(uT*1.3+n*30.))*1.25;}
 if(uCaps>0.)c=mix(c,uCapC,smoothstep(.87,.91,abs(p.y)+(n-.5)*.25));
 if(uSpots>0.){float s=fbm(p*5.,S+50,3.)+.2*(fine-.5);c=mix(c,uSpotC,smoothstep(.70,.77,s));if(uKind==0&&uBlot>0.)c=mix(c,mix(uP[2],uSpotC,.35),smoothstep(.58,.72,s)*.5);}
 if(uBlot>0.){float s=fbm(p*6.+3.,S+60,3.);c=mix(c,uBlotC,smoothstep(.73,.77,s));}
 if(uPole>0.)c=mix(c,uPoleC,smoothstep(.68,.86,p.y+(n-.5)*.3)*.85);
 if(uStreak>0.)c*=1.-.55*smoothstep(.6,.74,fbm(p*vec3(9.,2.,9.),S+70,3.))*smoothstep(-.2,-.4,p.y);
 if(uHeart>0.){float a=atan(p.x,p.z),b=asin(clamp(p.y,-1.,1.));float x=a*1.45+.1*(n-.5),y=b*1.5-.05,e=x*x+y*y-.32,g=e*e*e-x*x*y*y*y;float m=smoothstep(.006,-.006,g);c=mix(c,uHeartC*(.95+.1*fine),m);h*=1.-.8*m;}
 return vec4(c,h);}
float lumpy(vec2 a){float g=atan(a.y,a.x)+uRot*.5;return 1.+uLump*(sin(g*2.+1.)*.6+sin(g*3.+2.)*.4);}
vec4 ring(vec2 v,float half_){bool t=uTip>.9;float sq=t?2.8:.34;vec2 a=t?vec2(v.x*sq,v.y):vec2(v.x,v.y/sq);float d=length(a),r0=uRing>1.5?1.62:1.28,r1=uRing>1.5?1.78:2.28,e=fwidth(d);if((t?v.x:v.y)*half_<0.)return vec4(0);float k=(d-r0)/(r1-r0);float in_=smoothstep(-e/(r1-r0),0.,k)*smoothstep(1.+e/(r1-r0),1.,k);if(in_<=0.)return vec4(0);
 float n=ns(vec3(k*38.,1.,1.),S+80)*.5+ns(vec3(k*120.,1.,2.),S+81)*.3+.2;vec3 c=mix(uRingC[1],uRingC[2],smoothstep(.1,.45,k));c=mix(c,uRingC[0],smoothstep(.62,.8,k));float al=mix(.35,1.,n)*(.45+.55*smoothstep(.06,.3,k));if(uRing<1.5)al*=1.-.94*smoothstep(.60,.625,k)*smoothstep(.69,.665,k);
 float sh=1.;if(!t){vec2 l=vec2(uL.x,uL.y*sq+uL.z*.94);float m=length(l);l/=max(m,1e-3);float al2=dot(a,l),off=length(a-al2*l);sh=1.-.86*smoothstep(1.04,.94,off)*smoothstep(.1,-.25,al2);}
 return vec4(c*(.75+.45*n)*sh,al*in_*(uRing>1.5?.7:.96));}
void main() {
    uR = own.x; uRot = own.y; uA = own.z; uT = GameTime * 1200.0; uL = sun;
    uP = vec3[6](rgb(a.x), rgb(a.y), rgb(a.z), rgb(a.w), rgb(b.x), rgb(b.y));
    uAirC = rgb(b.z) * 255.0; uCrackC = rgb(b.w); uSpotC = rgb(c.x); uCapC = rgb(c.y); uBlotC = rgb(c.z); uPoleC = rgb(c.w); uHeartC = rgb(d.x);
    uRingC = vec3[3](rgb(d.y), rgb(d.z), rgb(d.w)); uGlow = rgb(e.x) * 255.0; uCrkC = rgb(e.y);
    uAir = float(e.z >> 0 & 1u); uCaps = float(e.z >> 1 & 1u); uPole = float(e.z >> 2 & 1u); uHeart = float(e.z >> 3 & 1u); uStreak = float(e.z >> 4 & 1u); uCrackle = float(e.z >> 5 & 1u); uBlot = float(e.z >> 6 & 1u); uSpots = float(e.z >> 7 & 1u); uSpot = float(e.z >> 8 & 1u); uAlien = float(e.z >> 9 & 1u); uHuge = float(e.z >> 10 & 1u); uCrack = float(e.z >> 11 & 1u); uGhost = float(e.z >> 12 & 1u);
    uSeed = float(e.w & 4095u); uKind = int(e.w >> 12 & 15u); uN = int(e.w >> 16);
    uSea = f.x; uCrater = f.y; uBands = f.z; uRing = f.w; uTip = g.x; uEgg = g.y; uLump = g.z; uBump = g.w; uSpotAt = h.xy;
S=int(uSeed);vec2 v=q;float aa=1.2/uR;oct=clamp(log2(uR)-.2,2.,7.);vec4 acc=vec4(0);
 if(uRing>0.)acc=ring(v,-1.);
 vec2 b=v;if(uEgg>0.){float c=abs(cos(uRot*.8));b.x/=1.+(uEgg-1.)*c;b.y*=1.12;}if(uLump>0.)b/=lumpy(b);
 float d=length(b);
 if(uKind==6){ // 恒星：米粒组织、黑子、日冕
  vec3 c=vec3(0);float a=0.;if(d<1.){float w=sqrt(1.-d*d);vec3 p=vec3(b.x,-b.y,w);float A=uRot*6.2832;p=vec3(p.x*cos(A)+p.z*sin(A),p.y,p.z*cos(A)-p.x*sin(A));float n=fbm(p*4.+uT*.02,S,oct),g=fbm(p*17.+vec3(0,uT*.07,0),S+5,min(4.,oct)),f=ridge(p*3.+uT*.015,S+8,5.);float sp=smoothstep(.70,.76,fbm(p*3.1,S+9,3.)+.1*(g-.5))*smoothstep(.62,.45,abs(p.y));c=ramp((n-.5)*1.5+.55+(g-.5)*.55+.3*smoothstep(.05,0.,f));c=mix(c,uP[0]*.28,sp*.85);c*=mix(.55,1.18,pow(w,.45));c+=uP[uN-1]*.12*w;a=smoothstep(0.,aa,1.-d);}
  float e=max(0.,d-1.),an=atan(b.y,b.x);float fl=fbm(vec3(cos(an)*2.2,sin(an)*2.2,e*1.4-uT*.05),S+14,4.);float gl=exp(-e*5.5)*.75+exp(-e*(2.1+2.6*(1.-fl)))*.38*fl*1.6;gl*=smoothstep(2.4,1.2,d);vec3 G=uGlow/255.;o=vec4(mix(G*gl,c,a),max(a,0.))*uA;o.a=a*uA;return;}
 if(d<1.+aa){float dd=min(d,.9995),w=sqrt(1.-dd*dd);vec2 u=b*(dd/max(d,1e-5));vec3 N=vec3(u,w);float ct=cos(uTip),st=sin(uTip),A=uRot*6.2832,ca=cos(A),sa=sin(A);
  #define OBJ(V) (vec3((V.x*ct-V.y*st)*ca+V.z*sa,-(V.x*st+V.y*ct),V.z*ca-(V.x*ct-V.y*st)*sa))
  vec3 p=OBJ(N),glow,g2;float wet,w2;vec4 L0=land(p,glow,wet);vec3 B=N;
  if(uR>7.&&uKind!=2&&uKind!=3){vec3 t1=normalize(cross(N,vec3(0.,1.,.02))),t2=cross(N,t1);float e=max(.006,1.1/uR);vec3 n1=normalize(N+t1*e),n2=normalize(N+t2*e);float h1=land(OBJ(n1),g2,w2).a,h2=land(OBJ(n2),g2,w2).a;B=normalize(N-(t1*(h1-L0.a)+t2*(h2-L0.a))/e*uBump);}
  float f=dot(N,uL),m=max(0.,dot(B,uL))*smoothstep(-.12,.1,f);m=m*1.14+.018;vec3 c=L0.rgb*m;c=mix(c,c*vec3(.55,.7,1.1),smoothstep(.15,-.1,f)*.5)+L0.rgb*vec3(.006,.009,.02);
  if(wet>0.){vec3 H=normalize(uL+vec3(0,0,1));c+=vec3(1.,.93,.8)*wet*(pow(max(0.,dot(N,H)),90.)*.75+pow(max(0.,dot(N,H)),14.)*.1)*smoothstep(0.,.2,f);}
  c+=glow*(uCrackle>0.?1.:smoothstep(.02,-.14,f)*.9);
  if(uKind==4){vec3 cp=p;float A2=uT*.012;cp=vec3(p.x*cos(A2)+p.z*sin(A2),p.y,p.z*cos(A2)-p.x*sin(A2));vec3 wv=vec3(fbm(cp*2.,S+41,4.),fbm(cp*2.+5.,S+42,4.),fbm(cp*2.+11.,S+43,4.))-.5;float cl=fbm(cp*vec3(2.3,4.,2.3)+wv*2.6,S+44,oct+.5),k=smoothstep(.53,.68,cl);vec3 cc=uAlien>0.?vec3(.95,.82,.78):vec3(.97,.98,1.);c=mix(c*(1.-.35*smoothstep(.5,.62,cl)),cc*(max(0.,f)*1.1+.02)*(.8+.3*cl),k*.93);}
  if(uRing>0.&&uTip<.9){float sy=(-u.y)*.34;float sd=abs(u.y+.12+uL.y*.3);c*=1.-.38*smoothstep(.09,.03,sd);}
  if(uAir>0.){float fr=pow(1.-w,2.6);vec3 ac=uAirC/255.;float day=smoothstep(-.25,.5,f);c=mix(c,ac*(.25+.85*day),fr*.78*day);c+=ac*pow(1.-w,6.)*.4*day;}
  float a=smoothstep(1.+aa,1.-aa*.3,d);acc=vec4(mix(acc.rgb*acc.a,c,a),max(a,acc.a*(1.-a)+a));acc.rgb/=max(acc.a,1e-4);}
 if(uAir>0.&&d>1.-aa){float e=(d-1.)*uR;float h=exp(-max(0.,d-1.)*22.)*smoothstep(1.22,1.05,d);vec2 dir=b/d;float day=smoothstep(-.45,.7,dot(dir,uL.xy)+.25*uL.z);vec3 ac=uAirC/255.;float ha=h*.62*day*smoothstep(3.,9.,uR)*(1.-smoothstep(1.+aa,1.-aa,d));acc=vec4((acc.rgb*acc.a+ac*ha*(1.-acc.a)),acc.a+ha*.25*(1.-acc.a));acc.rgb/=max(acc.a,1e-4);}
 if(uRing>0.){vec4 r=ring(v,1.);acc=vec4(acc.rgb*acc.a*(1.-r.a)+r.rgb*r.a,acc.a+r.a*(1.-acc.a));acc.rgb/=max(acc.a,1e-4);}
 float ga=uGhost>0.?.55+.35*sin(uRot*9.):1.;acc.rgb=pow(max(acc.rgb,0.),vec3(.92));o=vec4(acc.rgb*acc.a,acc.a)*uA*ga;}
