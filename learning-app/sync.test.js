import test from 'node:test'
import assert from 'node:assert/strict'
import {sync} from './worker.js'
import {combine,empty,normalize} from './progress.js'
test('старият изпит остава с 9 въпроса',()=>{
 const s=normalize({version:1,read:[true,false,true],lab:[false,true,false],pos:[78,0,1],last:2,history:[{id:1,a:Array(9).fill(1)}]})
 assert.equal(s.read.length,8);assert.equal(s.history[0].a.length,9);assert.equal(s.pos[0],78)
 assert.deepEqual(combine(s,s),s)
})
test('два едновременни записа и повторно свързване',async()=>{
 let rev=0,body
 const env={BUCKET:{async get(){const data=body;return data?{etag:String(rev),json:async()=>JSON.parse(data)}:null},
 async put(k,data,{onlyIf}){if(rev?onlyIf.etagMatches!==String(rev):onlyIf.etagDoesNotMatch!=='*')return null;body=data;return ++rev}}}
 const send=x=>sync(new Request('https://example.org/api/progress',{method:'POST',headers:{'x-education':'2','content-type':'application/json'},body:JSON.stringify(x)}),env)
 const a=empty(),b=empty();a.pos[3]=30;b.lab[5]=true
 a.history.push({id:42,a:Array(24).fill(0)});b.history.push({id:42,a:Array(24).fill(2)})
 await Promise.all([send(a),send(b)])
 const x=await (await send(empty())).json()
 assert.equal(x.pos[3],30);assert.equal(x.lab[5],true);assert.equal(x.history.length,2)
 assert.equal((await send({})).status,400);assert.equal(rev,2)
 assert.equal((await sync(new Request('https://example.org'),env)).status,403)
})
