<script setup lang="ts">
import {ref,computed,watch,nextTick} from 'vue'
import {Layers,LayoutDashboard,BookOpen,Headphones,ClipboardCheck,ChartNoAxesColumn,Play,ArrowRight,ChevronRight,Download,Upload,Check,Pause,RotateCcw,CodeXml,FileText,ExternalLink} from 'lucide-vue-next'
import {titles,lessons,qs} from './lessons'
const nav=['Начало','Уроци','Аудио','Изпит','Прогрес'],icons=[LayoutDashboard,BookOpen,Headphones,ClipboardCheck,ChartNoAxesColumn]
const tab=ref(0),msg=ref(''),key='edu-lab-1'
import chapters from './chapters.json'
import {empty,combine} from './progress.js'
const st=ref(empty()),status=ref('Свързване…'),dur=[89,87,87,42,38,45,45,47],step=ref(0)
function merge(x:any){st.value=combine(st.value,x)}
try{let raw=localStorage.getItem('edu-v2')||localStorage.getItem(key);if(raw){const old=JSON.parse(raw);merge(old);st.value.last=old.last}}catch{msg.value='Локалният архив е недостъпен.'}
let busy=false,timer:any
async function push(){
 if(busy)return
 busy=true
 const sent=JSON.stringify(st.value)
 try{
 const res=await fetch('/api/progress',{method:'POST',headers:{'Content-Type':'application/json','X-Education':'2'},body:sent,signal:AbortSignal.timeout(12000)})
 if(!res.ok)throw Error()
 const x=await res.json()
 const changed=sent!==JSON.stringify(st.value)
 const merged=combine(st.value,x)
 if(JSON.stringify(merged)!==JSON.stringify(st.value))st.value=merged
 status.value=changed?'Изчаква запис':'Синхронизирано'
 if(changed)setTimeout(push,1000)
 }catch{status.value='Изчаква връзка · нов опит автоматично'}finally{busy=false}
}
watch(st,()=>{try{localStorage.setItem('edu-v2',JSON.stringify(st.value))}catch{msg.value='Локалният запис не успя.'}
 if(!timer)timer=setTimeout(()=>{timer=null;push()},1800)
},{deep:true})
push()
setInterval(()=>{if(!document.hidden)push()},20000)
window.addEventListener('online',push)
window.addEventListener('focus',push)
document.addEventListener('visibilitychange',()=>{if(!document.hidden)push();else fetch('/api/progress',{method:'POST',headers:{'Content-Type':'application/json','X-Education':'2'},body:JSON.stringify(st.value),keepalive:true}).catch(()=>{})})
const traces=[
['Търсим 16 в [2, 4, 8, 11, 16, 23, 42]','Среда 11 < 16 → остават [16, 23, 42]','23 > 16 → остава [16]','Намерено на индекс 4.'],
['Добавяме 8 → [8]','Добавяме 2 → [2, 8]','Добавяме 5 → [2, 8, 5]','Добавяме 1 → [1, 2, 5, 8]','Изваждаме 1 → [2, 8, 5]'],
['A → B, C · B → D · C → D. Опашка [A]','Обработваме A → [B, C]','Обработваме B → [C, D]','C също води до D. Вече е маркиран → [D]','D е на две ребра от A.'],
['Дом → офис 9, дом → парк 2, парк → офис 3','От дома записваме парк 2 и офис 9.','Избираме парка с цена 2. През него 2 + 3 < 9.','Фиксираме офис с цена 5.'],
['Дни [3, 7, 2, 9] · ширина 3','[3, 7, 2] → 12','Излиза 3 → 9','Влиза 9 → [7, 2, 9] със сума 18.']]
const i=computed(()=>st.value.last),l=computed(()=>lessons[i.value]),count=computed(()=>st.value.lab.filter(Boolean).length),last=computed(()=>st.value.history.at(-1))
function score(h:any,j=-1){return h.a.reduce((n:number,v:number,k:number)=>n+Number((j<0||Math.floor(k/3)===j)&&v===qs[k][2]),0)}
const pct=(h:any)=>Math.round(score(h)*100/h.a.length)+'%', date=(id:number,d=0)=>{let t=new Date(id);t.setDate(t.getDate()+d);return t.toLocaleDateString('bg-BG')}
const val=ref(''),feedback=ref(''),n=ref(10),m=ref(10),sel=ref(0),bucket=ref(4)
const choices=['Ред и повторения','Само уникални кодове','Уникални и сортирани','Цена по код']
const picks=['ArrayList · [7, 3, 7, 5] · get(i) за O(1)','HashSet · {3, 5, 7} · редът не е гарантиран','TreeSet · [3, 5, 7] · O(log n) за добавяне','HashMap · {7 → 12 €, 3 → 8 €, 5 → 6 €}']
function go(t:number,j=i.value){step.value=0;tab.value=t;st.value.last=j;val.value=feedback.value='';window.scrollTo(0,0)}
function verify(){if(String(val.value)===l.value.solution){st.value.lab[i.value]=true;feedback.value='Точно така! '+l.value.why}else feedback.value='Опитай отново. Проследи кода ред по ред.'}
const audio=ref<HTMLAudioElement>(),track=ref(-1),playing=ref(false),speed=ref(1)
async function listen(j:number){
 let el=audio.value!
 if(track.value===j&&!el.paused){el.pause();return}
 if(track.value!==j){track.value=j;el.src='/'+(j+1)+'.mp3';el.currentTime=st.value.pos[j]>=(dur[j]-1)?0:st.value.pos[j]}
 el.playbackRate=speed.value
 try{await el.play()}catch{msg.value='Използвай връзката MP3 за слушане във външен плеър.'}
}
function saveTime(){let el=audio.value!;if(track.value>=0&&el.readyState>0)st.value.pos[track.value]=Math.max(st.value.pos[track.value],Math.floor(el.currentTime))}
function backup(){let a=document.createElement('a');a.href=URL.createObjectURL(new Blob([JSON.stringify(st.value)],{type:'application/json'}));a.download='education-'+Date.now()+'.json';a.click();setTimeout(()=>URL.revokeObjectURL(a.href),2000)}
async function restore(e:any){try{let f=e.target.files[0];if(!f||f.size>3000000)throw Error();merge(JSON.parse(await f.text()));msg.value='Напредъкът е обединен.'}catch{msg.value='Невалиден архив. Избери JSON от Education.'}e.target.value=''}
const attempt=ref<number[]|null>(null),q=ref(0),choice=ref(-1)
function start(){attempt.value=[];q.value=0;choice.value=-1;go(3)}
function submit(){if(choice.value<0)return;attempt.value!.push(choice.value);choice.value=-1;if(++q.value===24){st.value.history.push({id:Date.now(),a:[...attempt.value!]});attempt.value=null}window.scrollTo(0,0)}
</script>
<template>
<header><div class="wrap"><button class="brand" @click="go(0)"><Layers/>Education</button><nav><button v-for="(label,j) in nav" :class="{active:tab===j}" @click="go(j)"><component :is="icons[j]"/>{{label}}</button></nav><span class="avatar">ХМ</span></div></header>
<main class="wrap">
<button class="link sync" @click="push"><RotateCcw/>{{status}}</button><p v-if="msg" role="status">{{msg}} <button @click="msg=''">Затвори</button></p>
<template v-if="tab===0">
<div class="intro"><h1>Здравей, Христо!</h1><p>Структури от данни и алгоритми · Java 25</p></div>
<div class="grid"><div>
<section class="hero"><svg viewBox="0 0 360 295" aria-hidden="true">
<defs><pattern id="dots" width="17" height="17" patternUnits="userSpaceOnUse"><circle cx="4" cy="4" r="1" fill="#ffffff55"/></pattern></defs>
<rect width="360" height="295" fill="url(#dots)"/>
<g fill="none" stroke="#cfbfff" stroke-dasharray="5 6" stroke-width="1.5"><ellipse cx="198" cy="154" rx="157" ry="81" transform="rotate(-32 198 154)"/><ellipse cx="198" cy="154" rx="146" ry="131"/></g>
<g v-for="(color,k) in ['#b2a1ff','#92e7cc','#ffdb84']" :transform="'translate(190 '+(202-49*k)+')'"><path d="M-91 0L0 45 91 0V15L0 62 -91 15Z" :fill="color"/><path d="M-91 0L0 45V62L-91 15Z" fill="#24176555"/><path d="M-91 0L0 -46 91 0 0 45Z" :fill="color" stroke="#fff9" stroke-width="2"/></g>
<path d="M167 98l-17 8 17 8m44-16 17 8-17 8m-11-23-20 29" stroke="#654321" stroke-width="5" stroke-linecap="round" fill="none"/>
<g fill="#fff5c3"><path v-for="p in ['72 91','294 205','266 41']" :transform="'translate('+p+')'" d="M0 -12Q1 0 11 0Q1 1 0 12Q-1 1 -11 0Q-1 -1 0 -12"/></g><circle cx="80" cy="206" r="7" fill="#96edd9"/><circle cx="314" cy="119" r="6" fill="#ffda7c"/></svg>
<small>УРОК 0{{i+1}}　/　08</small><h2>{{titles[i]}}</h2><p>{{l.desc}}</p><div class="buttons"><button class="white" @click="go(1)">{{st.read[i]?'Преговор':'Към урока'}} <ArrowRight/></button><button class="ghost" @click="listen(i)"><component :is="playing&&track===i?Pause:Headphones"/>{{playing&&track===i?'Пауза':'Слушай'}}</button></div></section>
<h2>Учебна програма</h2>
</div>
<aside><section class="card"><h3>Моят напредък</h3><div class="stats"><div class="ring" :style="{'--v':count*45+'deg'}"><strong>{{count}}/8</strong></div><div><b>Решени задачи</b><p>{{st.read.filter(Boolean).length}} от 8 урока прочетени</p></div></div><button class="link" @click="go(4)">Виж подробности <ArrowRight/></button></section>
<section class="card exam"><ClipboardCheck/><h3>Провери знанията си</h3><p>{{last?'Последен резултат · '+pct(last):'24 въпроса · 8 теми'}}</p><button class="primary" @click="go(3)">{{last?'Към резултата':'Към изпита'}} <ArrowRight/></button></section></aside>
<div class="list"><button class="row" v-for="(t,j) in titles" @click="go(1,j)"><span :class="'tile t'+(j%3)"><component :is="[ChartNoAxesColumn,Layers,CodeXml][j%3]"/></span><span><b>{{t}}</b><em>{{lessons[j].desc}}</em></span><Check v-if="st.lab[j]"/><ChevronRight v-else/></button></div></div>
</template>
<template v-if="tab===1"><div class="buttons"><button v-for="(t,j) in titles" :class="{active:i===j}" @click="go(1,j)">{{j+1}}. {{t}}</button></div><h1>{{titles[i]}}</h1>
<div class="pair"><section class="card"><h3>{{l.desc}}</h3><p>{{l.body}}</p><button class="link" @click="listen(i)"><Headphones/> {{playing&&track===i?'Пауза':'Слушай урока'}}</button>
<details :key="i"><summary>Пълен текст на аудиото</summary><p class="trans">{{l.text}}</p></details>
<p><a :href="'https://github.com/HristoManov91/education/blob/main/java/'+l.path+'/README.md'" target="_blank">Education ↗</a> · <a :href="'https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/'+l.api+'.html'" target="_blank">Java 25 API ↗</a></p>
<button class="soft" @click="st.read[i]=true">{{st.read[i]?'✓ Прочетено':'Отбележи като прочетено'}}</button></section>
<section class="card sim"><small>ЕКСПЕРИМЕНТ</small>
<template v-if="!i"><h3>Колко сравнения?</h3><label>Поръчки n = {{n}}<input type="range" min="1" max="100" v-model.number="n"></label><label>Кодове m = {{m}}<input type="range" min="1" max="100" v-model.number="m"></label><b>Списък · {{n*m}} сравнения</b><meter :max="Math.max(n*m,n+m)" :value="n*m"/><b>Индекс · {{m}} добавяния + {{n}} търсения</b><meter :max="Math.max(n*m,n+m)" :value="n+m"/><p>Всички кодове липсват. Сравняваме брой действия от различен вид, без да измерваме време.</p></template>
<template v-if="i===1"><h3>Кое искаш да запазиш?</h3><p>Сканирани кодове · 7, 3, 7, 5</p><button v-for="(c,j) in choices" class="option" :class="{active:j===sel}" @click="sel=j">{{c}}</button><b>{{picks[sel]}}</b></template>
<template v-if="i===2"><h3>Къде отива ключът?</h3><p>Учебен модел с положителни числа. Кофа = ключ % брой кофи. Java използва друга формула.</p><button v-for="x in [2,4,8]" :class="{active:x===bucket}" @click="bucket=x">{{x}} кофи</button><div v-for="x in bucket" class="bin">{{x-1}} <b v-for="k in [5,9,13,2,7].filter(v=>v%bucket===x-1)">{{k}}</b></div></template><template v-if="i>=3"><h3>Стъпка {{step+1}} / {{traces[i-3].length}}</h3><p>{{traces[i-3][step]}}</p><button class="primary" @click="step=(step+1)%traces[i-3].length">{{step===traces[i-3].length-1?'Отначало':'Напред →'}}</button></template></section></div>
<details class="card" :key="i"><summary>Пълен урок от Education · примери, тестове и източници</summary><article v-html="chapters[i]"></article></details><section class="card"><small>JAVA · ЗАДАЧА {{i+1}}</small><h3>{{l.task}}</h3><pre>{{l.code}}</pre><form class="buttons" @submit.prevent="verify"><input type="number" placeholder="Твоят отговор" aria-label="Число" v-model.trim="val" @input="feedback='' " required><button class="primary">Провери</button></form><p aria-live="polite">{{feedback}}</p><button v-if="st.lab[i]" class="link" @click="i<7?go(1,i+1):go(3)">{{i<7?'Следващ урок':'Към изпита'}} <ArrowRight/></button></section></template>
<template v-if="tab===2"><h1>Аудиоуроци</h1><p>Български · синтетичен глас · свали MP3 за слушане без интернет.</p><section class="card" v-for="(t,j) in titles"><div class="buttons"><button class="primary" @click="listen(j)"><component :is="playing&&track===j?Pause:Play"/>{{playing&&track===j?'Пауза':'Слушай'}}</button><b>{{t}}</b><a :href="'/'+(j+1)+'.mp3'" :download="'Java-0'+(j+1)+'.mp3'"><Download/> MP3</a></div><p>{{st.pos[j]}} / {{dur[j]}} сек. · <button class="link" @click="go(1,j)">Към задачата →</button></p><details><summary>Текст на урока</summary><p class="trans">{{lessons[j].text}}</p></details></section></template>
<template v-if="tab===3"><h1>Изпит</h1><section class="card narrow" v-if="attempt"><small>ВЪПРОС {{q+1}} / 24</small><progress :value="q+1" max="24"/><h2>{{qs[q][0]}}</h2><button class="option" v-for="(x,j) in qs[q][1]" :class="{active:choice===j}" @click="choice=j">{{x}}</button><button class="primary" :disabled="choice<0" @click="submit">{{q===23?'Виж резултата':'Следващ въпрос'}} <ArrowRight/></button></section>
<section class="card narrow" v-else><h2>{{last?pct(last)+' · '+score(last)+' от '+last.a.length+' верни':'Готов ли си за проверка?'}}</h2><p>По 3 въпроса на тема с еднаква тежест. Процентът показва точността на този опит. При повторение въпросите са същите. Незавършен опит се губи при презареждане.</p><template v-if="last"><div v-for="(t,j) in titles.slice(0,last.a.length/3)"><button class="link" @click="go(1,j)">{{t}} · {{score(last,j)}}/3 · {{Math.round(score(last,j)*100/3)}}% →</button></div><details v-for="(item,k) in qs.slice(0,last.a.length)"><summary>{{last.a[k]===item[2]?'✓':'✗'}} {{item[0]}}</summary><p>Твоят отговор — {{item[1][last.a[k]]}}. Верен отговор — {{item[1][item[2]]}}. {{item[3]}}</p></details></template><button class="primary" @click="start">{{last?'Нов опит':'Започни изпита'}} <ArrowRight/></button></section></template>
<template v-if="tab===4"><h1>Моят напредък</h1><div class="pair"><section class="card"><h3>По теми</h3><div v-for="(t,j) in titles"><button class="link" @click="go(1,j)">{{t}} ↗</button><p>{{st.read[j]?'Прочетено':'За четене'}} · {{st.lab[j]?'Решена задача':'За упражнение'}} · {{last&&last.a.length>j*3?score(last,j)+'/3 верни':'Без изпит'}}</p></div></section><section class="card"><h3>История на изпитите</h3><p v-if="!last">Все още няма завършен опит.</p><p v-for="h in [...st.history].reverse()">{{date(h.id)}} · {{score(h)}}/{{h.a.length}} · <b>{{pct(h)}}</b></p><template v-if="last"><b>Предложени преговори</b><p v-for="d in [1,7,30]">D+{{d}} · {{date(last.id,d)}}</p></template><button class="primary" @click="go(3)">Към изпита</button></section></div>
<section class="card"><h3>От телефона към лаптопа</h3><p>Прогресът се обединява автоматично при връзка със същия личен сайт. JSON служи за резервно копие. Аудиото пази най-далечната достигната секунда. Онлайн проверка на всеки 20 секунди. Изнеси JSON файл и го отвори на другото устройство. Импортът обединява резултатите и запазва по-далечната аудиопозиция. Изпрати файла само на себе си.</p><div class="buttons"><button class="primary" @click="backup"><Download/>Изнеси JSON</button><button class="soft" @click="$refs.file.click()"><Upload/>Импорт</button><input hidden type="file" ref="file" accept=".json" @change="restore"></div></section></template>
<footer>Education · Java 25 <a href="/architecture.md" download>Архитектурен анализ ↓</a></footer>
</main>
<div class="player" v-show="track>=0"><b>{{titles[track]}}</b><audio controls ref="audio" @timeupdate="saveTime" @play="playing=true" @pause="playing=false"/><select v-model.number="speed" @change="audio.playbackRate=speed" aria-label="Скорост"><option v-for="s in [0.75,1,1.25,1.5,2]" :value="s">{{s}}×</option></select><button aria-label="Затвори" @click="audio.pause();track=-1">✕</button></div>
</template>
