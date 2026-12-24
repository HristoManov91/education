export const N=8
export function empty(){
 const slots=v=>Array(N).fill(v)
 return {version:2,read:slots(false),lab:slots(false),pos:slots(0),last:0,history:[]}
}
// Индексите на първите три урока и деветте въпроса са запазени.
export function normalize(x){
 const n=x.version===1?3:x.version===2?N:0
 const check=(a,f)=>Array.isArray(a)&&a.length===n&&a.every(f)
 const bool=v=>typeof v==='boolean'
 if(!n||!check(x.read,bool)||!check(x.lab,bool)||!check(x.pos,v=>Number.isSafeInteger(v)&&v>=0&&v<7200)||!Number.isInteger(x.last)||x.last<0||x.last>=n||!Array.isArray(x.history))throw Error('Invalid progress')
 const s=empty()
 for(const k of ['read','lab','pos'])s[k].splice(0,n,...x[k])
 s.last=x.last
 s.history=x.history.map(({id,a})=>{
 if(!Number.isSafeInteger(id)||id<1||id>8640000000000000||!Array.isArray(a)||![9,24].includes(a.length)||!a.every(v=>[0,1,2].includes(v)))throw Error('Invalid attempt')
 return {id,a:[...a]}
 })
 return s
}
export function combine(left,right){
 const a=normalize(left),b=normalize(right)
 for(let i=0;i<N;i++){a.read[i]||=b.read[i];a.lab[i]||=b.lab[i];a.pos[i]=Math.max(a.pos[i],b.pos[i])}
 const map=new Map([...a.history,...b.history].map(h=>[JSON.stringify(h),h]))
 a.history=[...map.values()].sort((x,y)=>x.id-y.id||x.a.join('').localeCompare(y.a.join('')))
 return a
}
