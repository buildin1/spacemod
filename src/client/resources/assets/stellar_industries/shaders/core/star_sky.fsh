#version 330
#extension GL_ARB_separate_shader_objects : require

// Made by tools/gen/star_map.py, do not change it here.
#include <minecraft:globals.glsl>

layout(location = 0) in vec2 q;
layout(location = 1) flat in vec2 uCam;

layout(location = 0) out vec4 o;

float h(ivec2 p,int s){uint h=uint(p.x)*374761393u^uint(p.y)*668265263u^uint(s)*1103515245u;h=(h^(h>>13))*1274126177u;return float((h^(h>>16))>>8)/16777216.;}
float n(vec2 x,int s){ivec2 i=ivec2(floor(x));vec2 f=fract(x);f=f*f*(3.-2.*f);return mix(mix(h(i,s),h(i+ivec2(1,0),s),f.x),mix(h(i+ivec2(0,1),s),h(i+1,s),f.x),f.y);}
float fb(vec2 p,int s){float v=0.,a=.5;for(int i=0;i<6;i++){v+=a*n(p,s+i);p=mat2(1.6,1.2,-1.2,1.6)*p;a*=.5;}return v;}
void main(){vec2 p=q;float uT=GameTime*1200.0,uFlat=0.,uFade=0.;vec3 c=vec3(.016,.021,.038);if(uFlat<.5){vec2 g=p+uCam*.02;float band=exp(-pow((g.y+g.x*.28)/.62,2.));vec2 w=vec2(fb(g*1.6,3),fb(g*1.6+7.,9))-.5;float d=fb(g*2.2+w*1.5,20),e=fb(g*4.6+w*2.+3.,31);float k=band*smoothstep(.36,.86,d);c+=k*vec3(.10,.125,.235)*(.6+e);c+=band*smoothstep(.55,.85,e)*smoothstep(.45,.75,d)*vec3(.16,.085,.12)*.7;c*=1.-.45*band*smoothstep(.5,.66,fb(g*3.1+w+11.,41));
  for(int l=0;l<3;l++){float sc=34.+float(l)*38.;vec2 x=(p+uCam*(.012+.014*float(l)))*sc;ivec2 i=ivec2(floor(x));float r=h(i,60+l);if(r>.8-.18*band){vec2 o2=vec2(h(i,70+l),h(i,80+l))*.7+.15;float s=pow(h(i,90+l),6.),dd=length(fract(x)-o2)/(.035+.06*s);float tw=.8+.2*sin(uT*(1.+3.*h(i,95+l))+40.*r);c+=mix(vec3(1.,.82,.66),vec3(.72,.85,1.),h(i,99+l))*(.22+.9*s)*exp(-dd*dd)*tw;}}}
 c=mix(c,vec3(.78,.9,1.),uFade);o=vec4(c,1);}
