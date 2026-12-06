window.createCprScene=function(onStageChange=()=>{},onBeat=()=>{},onPlayState=()=>{}){

const $=i=>document.getElementById('cpr-'+i),C=$('canvas'),X=C.getContext('2d'),W=960,H=540,R=Math.min(window.devicePixelRatio||1,1.5);
C.width=W*R;C.height=H*R;
const L=(a,b,t)=>a+(b-a)*t,cl=(v,a=0,b=1)=>Math.max(a,Math.min(b,v)),ez=t=>{t=cl(t);return t*t*(3-2*t)};
const CX=341,FL=418,BPM=110,SK1='#f0c8a4',SK2='#c48c66';
const P=[[250,398],[268,382],[300,370],[335,365],[375,368],[430,375],[470,378],[482,378]];
let dp=0;
function chestSurfaceY(x){let y=P[7][1];if(x<=250)y=P[0][1];else for(let i=0;i<7;i++)if(x<=P[i+1][0]){y=L(P[i][1],P[i+1][1],ez((x-P[i][0])/(P[i+1][0]-P[i][0])));break}return y+dp*Math.exp(-(((x-CX)/34)**2))}
function limb(ax,ay,bx,by,w1,w2,c1,c2){const dx=bx-ax,dy=by-ay,l=Math.hypot(dx,dy)||1,nx=-dy/l,ny=dx/l,th=Math.atan2(ny,nx),g=X.createLinearGradient(ax+nx*w1,ay+ny*w1,ax-nx*w1,ay-ny*w1);g.addColorStop(0,c1);g.addColorStop(1,c2);X.fillStyle=g;X.beginPath();X.moveTo(ax+nx*w1,ay+ny*w1);X.lineTo(bx+nx*w2,by+ny*w2);X.arc(bx,by,w2,th,th-Math.PI,true);X.lineTo(ax-nx*w1,ay-ny*w1);X.arc(ax,ay,w1,th+Math.PI,th,true);X.closePath();X.fill();X.strokeStyle='rgba(8,20,35,.2)';X.lineWidth=1;X.stroke()}
function ell(x,y,rx,ry,f,r=0){X.fillStyle=f;X.beginPath();X.ellipse(x,y,rx,ry,r,0,7);X.fill()}
function rr(x,y,w,h,r,f){X.fillStyle=f;X.beginPath();if(X.roundRect){X.roundRect(x,y,w,h,r)}else{const q=Math.min(r,w/2,h/2);X.moveTo(x+q,y);X.arcTo(x+w,y,x+w,y+h,q);X.arcTo(x+w,y+h,x,y+h,q);X.arcTo(x,y+h,x,y,q);X.arcTo(x,y,x+w,y,q)}X.fill()}
function lg(x0,y0,x1,y1,a,b,c){const g=X.createLinearGradient(x0,y0,x1,y1);g.addColorStop(0,a);if(c){g.addColorStop(.55,b);g.addColorStop(1,c)}else g.addColorStop(1,b);return g}
function ik(sx,sy,tx,ty,a,b,dir){const dx=tx-sx,dy=ty-sy,d=Math.min(Math.hypot(dx,dy),a+b-.4),k=(a*a-b*b+d*d)/(2*d),h=Math.sqrt(Math.max(a*a-k*k,0)),ux=dx/d,uy=dy/d;return[sx+ux*k-uy*h*dir,sy+uy*k+ux*h*dir,sx+ux*d,sy+uy*d]}
/* ---------- state ---------- */
const S=[
{t:'1. בטיחות ותגובה',d:'מוודאים שהמקום בטוח לגשת אליו ובודקים אם האדם מגיב. אם אין תגובה — עוברים מיד להזעקת עזרה.',z:[1,480,270],cw:0,ph:0,sp:1,aed:0},
{t:'2. הזעקת עזרה — 101',d:'מזעיקים את מוקד 101, מפעילים רמקול ופועלים לפי הנחיות המוקדן.',z:[1,480,270],cw:0,ph:1,sp:0,aed:0},
{t:'3. מיקום הידיים',d:'המחשת מיקום הידיים על מרכז החזה. התנוחה מוצגת להמחשה בלבד עד לאימות על ידי מדריך החייאה מוסמך.',z:[1.8,CX,322],cw:1,ph:0,sp:0,aed:0},
{t:'4. לחיצות על החזה',d:'הדמיית תנועת לחיצות ושחרור. הערכים הרפואיים הם טיוטה שיש לאמת מול הנחיות מד״א ואיש מקצוע מוסמך.',z:[1.45,350,300],cw:1,ph:0,sp:0,aed:0},
{t:'5. מכשיר AED',d:'אם מכשיר AED זמין, מפעילים אותו ופועלים לפי ההוראות הקוליות שלו והנחיות מוקד 101. השימוש עצמו אינו מודגם כאן.',z:[1,480,270],cw:1,ph:0,sp:0,aed:1}
];

let st=0,playing=false,spd=1,T=0,ct=0,cnt=0,man=null,aud=null,snd=false,rafId=0,alive=true;
const cur={cw:0,ph:0,sp:1,aed:0,z:1,fx:480,fy:270,mk:0};
function beep(){if(!snd)return;aud=aud||new(window.AudioContext||window.webkitAudioContext)();const o=aud.createOscillator(),g=aud.createGain();o.frequency.value=880;g.gain.setValueAtTime(.18,aud.currentTime);g.gain.exponentialRampToValueAtTime(.001,aud.currentTime+.09);o.connect(g);g.connect(aud.destination);o.start();o.stop(aud.currentTime+.1)}
const dep=p=>p<.42?ez(p/.42):p<.5?1:p<.92?1-ez((p-.5)/.42):0;
const phase=()=>man!==null?man:(ct*BPM/60)%1;
/* ---------- drawing ---------- */
function bg(){X.fillStyle=lg(0,-300,0,410,'#e9eff5','#c9d6e2');X.fillRect(-500,-400,2000,812);
X.fillStyle='rgba(255,255,255,.4)';X.beginPath();X.moveTo(80,-300);X.lineTo(300,-300);X.lineTo(520,410);X.lineTo(250,410);X.fill();
rr(838,176,70,92,8,'#2e8f6a');rr(846,184,54,76,5,'#e9f6ef');X.fillStyle='#2e8f6a';X.fillRect(870,196,10,34);X.fillRect(858,208,34,10);
X.fillStyle=lg(0,408,0,700,'#8ea6b9','#5f788e');X.fillRect(-500,408,2000,600);
rr(100,414,780,40,12,lg(0,414,0,454,'#4f8aa3','#38677d'));ell(480,421,330,9,'rgba(8,22,40,.38)')}
function head(hx,hy,look){ell(hx-21,hy+3,4.5,7,'#cf9a74');ell(hx+21,hy+3,4.5,7,'#cf9a74');
const g=X.createRadialGradient(hx-8,hy-9,4,hx,hy,30);g.addColorStop(0,'#f6d3b3');g.addColorStop(1,SK2);ell(hx,hy,21,25,g);
X.fillStyle='#2a2320';X.beginPath();X.ellipse(hx,hy-6,22.5,21,0,Math.PI,2*Math.PI);X.fill();X.fillRect(hx-22,hy-8,4,13);X.fillRect(hx+18,hy-8,4,13);
X.strokeStyle='#2a2320';X.lineWidth=2.4;X.lineCap='round';X.beginPath();X.moveTo(hx-15,hy-4);X.lineTo(hx-5,hy-5.5);X.moveTo(hx+5,hy-5.5);X.lineTo(hx+15,hy-4);X.stroke();
for(const s of[-1,1]){ell(hx+s*9.5,hy+1,4,2.6,'#fff');ell(hx+s*9.5+look*s*0,hy+1.8,1.9,1.9,'#2b2118');X.strokeStyle='#7a5238';X.lineWidth=1.3;X.beginPath();X.arc(hx+s*9.5,hy+1.4,4,Math.PI*1.1,Math.PI*1.9);X.stroke()}
X.strokeStyle='#b27c58';X.lineWidth=1.5;X.beginPath();X.moveTo(hx,hy-1);X.quadraticCurveTo(hx-3,hy+8,hx-2,hy+10);X.lineTo(hx+3,hy+10);X.stroke();
const o=cur.sp*Math.abs(Math.sin(T*8))*3.2;ell(hx,hy+16,5.5,1.6+o,o>.6?'#7a2f35':'#b2605f')}
function rescuerBody(){const sy=L(205,218,cur.cw)+dp,hy=338;
limb(CX-24,hy,CX-66,398,22,17,'#59616f','#2f3540');limb(CX+24,hy,CX+66,398,22,17,'#59616f','#2f3540');
rr(CX-38,hy-26,76,42,14,lg(CX-40,0,CX+40,0,'#566070','#2b313b'));
X.fillStyle=lg(CX-44,0,CX+44,0,'#4aa5ab','#2e7279','#1f545b');X.beginPath();X.moveTo(CX-42,sy+10);X.quadraticCurveTo(CX-46,sy-6,CX-20,sy-8);X.lineTo(CX+20,sy-8);X.quadraticCurveTo(CX+46,sy-6,CX+42,sy+10);X.lineTo(CX+33,hy-8);X.quadraticCurveTo(CX,hy+4,CX-33,hy-8);X.closePath();X.fill();
limb(CX,sy-6,CX,sy-26,10,9,SK1,SK2);
X.fillStyle='#1b4a50';X.beginPath();X.moveTo(CX-17,sy-10);X.lineTo(CX,sy+14);X.lineTo(CX+17,sy-10);X.lineTo(CX+10,sy-12);X.lineTo(CX,sy+4);X.lineTo(CX-10,sy-12);X.fill();
head(CX,sy-46,1)}
function patient(){
const leg=(o,a,b)=>{X.fillStyle=lg(0,372+o,0,FL,a,b);X.beginPath();X.moveTo(470,378+o);X.bezierCurveTo(540,376+o,580,370+o,630,371+o);X.bezierCurveTo(680,372+o,712,379+o,738,382+o);X.lineTo(738,FL);X.lineTo(470,FL);X.fill()};
leg(-8,'#36445d','#1e2737');leg(0,'#4c5d7c','#263146');
for(const o of[-8,0]){X.fillStyle=o?'#1b2230':'#141a26';X.beginPath();X.moveTo(736,380+o);X.bezierCurveTo(760,372+o,788,380+o,796,398+o);X.lineTo(798,FL);X.lineTo(736,FL);X.fill()}
const hx=203,hy=392;ell(hx,hy,30,26,lg(hx,hy-26,hx,hy+26,'#e8bd98','#c08a64'));
X.save();X.beginPath();X.ellipse(hx,hy,30,26,0,0,7);X.clip();X.fillStyle='#3a2c24';X.beginPath();X.moveTo(160,350);X.lineTo(196,360);X.lineTo(199,382);X.lineTo(206,420);X.lineTo(160,430);X.fill();X.restore();
ell(203,387,4,6,'#bf8a64');X.strokeStyle='#8a5c40';X.lineWidth=1.5;X.beginPath();X.arc(190,375,4,.2,Math.PI-.2);X.stroke();
X.fillStyle='#e0b28c';X.beginPath();X.moveTo(207,367);X.quadraticCurveTo(212,355,218,367);X.fill();X.strokeStyle='#a56f50';X.beginPath();X.moveTo(222,376);X.lineTo(227,378);X.stroke();
limb(222,395,268,391,13,12,'#b9855f','#e4b891');
X.beginPath();X.moveTo(256,FL);for(let x=256;x<=482;x+=6)X.lineTo(x,chestSurfaceY(x));X.lineTo(482,FL);X.closePath();X.fillStyle=lg(0,362,0,FL,'#a9bdda','#566b92');X.fill();
const k=dp/13,rg=X.createRadialGradient(CX,chestSurfaceY(CX),2,CX,chestSurfaceY(CX)+6,46);rg.addColorStop(0,`rgba(20,35,60,${.32*k})`);rg.addColorStop(1,'rgba(20,35,60,0)');X.fillStyle=rg;X.fillRect(280,350,130,70);
X.strokeStyle='rgba(255,255,255,.35)';X.lineWidth=2;X.beginPath();for(let x=262;x<=480;x+=6)x>262?X.lineTo(x,chestSurfaceY(x)+1.5):X.moveTo(x,chestSurfaceY(x)+1.5);X.stroke();
limb(280,397,350,409,12,10,'#4d6286','#7f97bf');limb(350,409,436,411,10,8.5,'#4d6286','#7f97bf');ell(446,411,10,6.5,SK2)}
function arm(sx,sy,tx,ty,dir){const[ex,ey,wx,wy]=ik(sx,sy,tx,ty,73,73,dir);limb(sx,sy,ex,ey,14,11,'#3f959b','#235e65');limb(ex,ey,wx,wy,11,8.6,'#3a8c92','#205a61');ell(ex,ey,10.5,10.5,'rgba(25,80,88,.35)');return[wx,wy]}
function front(){const sy=L(205,218,cur.cw)+dp,cw=cur.cw,ph=cur.ph,hy=chestSurfaceY(CX)-7;
const rest=[[CX-42,334],[CX+42,334]],chest=[[CX-6,hy-3],[CX+6,hy-3]],phn=[CX+70,288];
const A=[L(rest[0][0],chest[0][0],cw),L(rest[0][1],chest[0][1],cw)];
let B=[L(rest[1][0],phn[0],ph),L(rest[1][1],phn[1],ph)];B=[L(B[0],chest[1][0],cw),L(B[1],chest[1][1],cw)];
const a=arm(CX-40,sy+8,A[0],A[1],1),b=arm(CX+40,sy+8,B[0],B[1],-1);
if(cw<.8){ell(a[0],a[1]+2,9,7.5,SK1);ell(b[0],b[1]+2,9,7.5,SK1)}
if(ph>.02){X.save();X.globalAlpha=ph;X.translate(b[0],b[1]);rr(-13,-48,26,48,6,'#18202e');rr(-10,-44,20,38,3,lg(0,-44,0,-6,'#59a8e0','#2f78b5'));X.fillStyle='#fff';X.font='700 11px system-ui,sans-serif';X.textAlign='center';X.fillText('101',0,-22);ell(0,2,9,7,SK1);
X.strokeStyle='#2f78b5';X.lineWidth=2;for(let i=0;i<3;i++){X.globalAlpha=ph*(.8-((T*1.6+i/3)%1)*.8);X.beginPath();X.arc(0,-26,22+((T*1.6+i/3)%1)*18,-.8,.8);X.stroke()}X.restore()}
if(cw>.7){const al=cl((cw-.7)/.3);X.globalAlpha=al;const x=CX,y=hy;ell(x,y+8,26,5,'rgba(10,20,35,.3)');ell(x+2,y+2,20,8.5,'#c9946d');ell(x,y-2,22,9.5,lg(x,y-10,x,y+6,'#efc3a0','#d9a47e'));
X.strokeStyle='#9d6a48';X.lineWidth=1.3;for(let i=-3;i<=3;i++){X.beginPath();X.moveTo(x+i*5.4,y-9);X.lineTo(x+i*5.4+1.6,y+1);X.stroke()}
ell(x-15,y-4,5,3,'rgba(255,255,255,.35)');X.globalAlpha=1}}
function overlay(){
const m=cur.mk;
if(m>.02){X.globalAlpha=m;X.lineCap='round';const tr=(a,b,c,w)=>{X.strokeStyle=c;X.lineWidth=w;X.beginPath();for(let x=a;x<=b;x+=4)x>a?X.lineTo(x,chestSurfaceY(x)-1):X.moveTo(x,chestSurfaceY(x)-1);X.stroke()};tr(286,360,'rgba(255,255,255,.7)',7);tr(323,360,'#2f6fe0',7);const r=14+Math.sin(T*5)*3,cy=chestSurfaceY(CX)-1;X.strokeStyle='#2f6fe0';X.lineWidth=2.5;X.beginPath();X.arc(CX,cy,r,0,7);X.stroke();X.font='700 15px system-ui,"Segoe UI",Arial,sans-serif';X.direction='rtl';X.textAlign='right';const t='אזור מרכז החזה',w=X.measureText(t).width+22;rr(285-w,270,w,30,15,'#fff');X.fillStyle='#17407a';X.fillText(t,274,291);X.strokeStyle='#fff';X.lineWidth=2;X.beginPath();X.moveTo(285,290);X.lineTo(CX-r*.7,cy-r*.7);X.stroke();X.globalAlpha=1}
if(cur.sp>.02){X.globalAlpha=cur.sp;const s=1+Math.sin(T*5)*.03,bx=CX+112,by=118;X.save();X.translate(bx,by);X.scale(s,s);X.fillStyle='#fff';X.beginPath();if(X.roundRect){X.roundRect(-70,-24,140,48,24)}else{X.rect(-70,-24,140,48)}X.moveTo(-40,22);X.lineTo(-62,44);X.lineTo(-18,24);X.fill();X.font='800 19px system-ui,"Segoe UI",Arial,sans-serif';X.direction='rtl';X.textAlign='center';X.fillStyle='#17407a';X.fillText('שומע אותי?',0,6);X.restore();X.globalAlpha=1}
if(cur.aed>.02){X.globalAlpha=cur.aed;const r=49+Math.sin(T*3)*4;X.strokeStyle='#dc2626';X.lineWidth=4;X.beginPath();X.arc(873,221,r,0,Math.PI*2);X.stroke();rr(785,145,176,34,16,'#fff');X.fillStyle='#17407a';X.font='700 16px system-ui,"Segoe UI",Arial,sans-serif';X.direction='rtl';X.textAlign='center';X.fillText('מכשיר AED',873,167);X.globalAlpha=1}
}
function draw(){X.setTransform(R,0,0,R,0,0);X.save();X.translate(W/2,H/2);X.scale(cur.z,cur.z);X.translate(-cur.fx,-cur.fy);bg();rescuerBody();patient();front();overlay();X.restore();
X.setTransform(R,0,0,R,0,0);const v=X.createRadialGradient(W/2,H/2,H*.45,W/2,H/2,H*.95);v.addColorStop(0,'rgba(10,25,45,0)');v.addColorStop(1,'rgba(10,25,45,.32)');X.fillStyle=v;X.fillRect(0,0,W,H);
const k=X.createRadialGradient(150,40,10,150,40,520);k.addColorStop(0,'rgba(255,246,228,.22)');k.addColorStop(1,'rgba(255,246,228,0)');X.fillStyle=k;X.fillRect(0,0,W,H)}
/* ---------- app-integrated controls ---------- */
function ui(){
 $('tabs').querySelectorAll('button').forEach((b,i)=>b.setAttribute('aria-selected',i===st));
 $('title').textContent=S[st].t.split('. ').slice(1).join('. ');
 $('desc').textContent=S[st].d;$('slider').disabled=st!==3;
 $('count').textContent=st===3?('לחיצות בהדמיה: '+cnt+' · קצב הדגמה '+BPM+' לדקה'):'';
 $('progress').style.width=((st+1)/S.length*100)+'%';
 $('pp').textContent=playing?'השהיה':'הפעלה';$('pp').setAttribute('aria-pressed',String(playing));
}
function setPlaying(v){playing=!!v;if(playing&&man!==null){ct=man*60/BPM;man=null}onPlayState(playing);ui()}
function go(n){st=cl(n,0,S.length-1);ct=0;cnt=0;man=null;onBeat(0);onStageChange(st);ui()}
S.forEach((s,i)=>{const b=document.createElement('button');b.type='button';b.setAttribute('role','tab');b.textContent=s.t;b.onclick=()=>go(i);$('tabs').append(b)});
$('pp').onclick=()=>setPlaying(!playing);$('pv').onclick=()=>go(st-1);$('nx').onclick=()=>go(st+1);
$('speed').querySelectorAll('[data-s]').forEach(b=>b.onclick=()=>{spd=+b.dataset.s;$('speed').querySelectorAll('[data-s]').forEach(x=>x.setAttribute('aria-pressed',String(x===b)))});
$('snd').onclick=e=>{snd=!snd;e.target.setAttribute('aria-pressed',String(snd));if(snd)beep()};
$('slider').oninput=e=>{setPlaying(false);man=e.target.value/100;ui()};
let last=performance.now();
function frame(now){
 if(!alive)return;
 const rd=Math.min((now-last)/1000,.05);last=now;const dt=rd*spd;
 if(playing){T+=dt;if(st===3){const p=ct*BPM/60;ct+=dt;if(Math.floor(ct*BPM/60)>Math.floor(p)){cnt++;beep();$('count').textContent='לחיצות בהדמיה: '+cnt+' · קצב הדגמה '+BPM+' לדקה';onBeat(cnt)}}}
 const g=S[st],k=1-Math.exp(-rd*4);
 cur.cw+=(g.cw-cur.cw)*k;cur.ph+=(g.ph-cur.ph)*k;cur.sp+=(g.sp-cur.sp)*k;cur.aed+=((g.aed||0)-cur.aed)*k;
 cur.z+=(g.z[0]-cur.z)*k*.8;cur.fx+=(g.z[1]-cur.fx)*k*.8;cur.fy+=(g.z[2]-cur.fy)*k*.8;cur.mk+=((st===2?1:0)-cur.mk)*k;
 const p=phase();dp=st===3?13*dep(p):0;if(st===3&&playing)$('slider').value=p*100;
 draw();rafId=requestAnimationFrame(frame)
}
ui();onStageChange(st);rafId=requestAnimationFrame(frame);
return {go:n=>go(n),play:()=>setPlaying(true),pause:()=>setPlaying(false),reset:()=>{setPlaying(false);T=0;ct=0;cnt=0;man=null;go(0);onBeat(0)},destroy:()=>{alive=false;if(rafId)cancelAnimationFrame(rafId);if(aud){try{aud.close()}catch(e){}}}};

};