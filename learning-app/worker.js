import {empty,combine,normalize} from './progress.js'
// Един собственик. Не публикувай този Worker за споделена аудитория.
export async function sync(request,env){
 const reply=(value,status=200)=>Response.json(value,{status,headers:{'Cache-Control':'private, no-store'}})
 if(request.method!=='POST'||request.headers.get('content-type')!=='application/json'||request.headers.get('x-education')!=='2')return reply(null,403)
 const body=await request.text()
 if(body.length>1000000)return reply(null,413)
 let incoming
 try{incoming=normalize(JSON.parse(body))}catch{return reply(null,400)}
 const key='education/v2.json'
 for(let i=0;i<5;i++){
 const old=await env.BUCKET.get(key)
 const prev=old?await old.json():empty()
 const merged=combine(prev,incoming)
 const data=JSON.stringify(merged)
 if(data===JSON.stringify(prev))return reply(merged)
 const saved=await env.BUCKET.put(key,data,{onlyIf:old?{etagMatches:old.etag}:{etagDoesNotMatch:'*'}})
 if(saved)return reply(merged)
 }
 return reply(null,409)
}
export default {async fetch(request,env){
 if(new URL(request.url).pathname==='/api/progress')return sync(request,env)
 return env.ASSETS.fetch(request)
}}
