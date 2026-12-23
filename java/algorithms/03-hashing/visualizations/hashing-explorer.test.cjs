// Чист модел от HTML: независими fixtures и гранични случаи; без DOM/npm.
'use strict';
const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const html=fs.readFileSync(__dirname+'/'+__filename.split(/[\\/]/).at(-1).replace('.test.cjs','.html'),'utf8');
const model=vm.runInNewContext(html.match(/<script id="model">([\s\S]*?)<\/script>/)[1]+'\nModel');
let cases=0;
const eq=(a,b)=>{assert.deepEqual(JSON.parse(JSON.stringify(a)),JSON.parse(JSON.stringify(b)));cases++;};
const reject=(fn)=>{assert.throws(fn);cases++;};
const run=(...args)=>{const r=model.run(...args);assert.ok(r.frames.length);cases++; for(const f of r.frames){assert.ok(typeof f.message==='string'&&Array.isArray(f.groups));for(const g of f.groups)assert.ok(g.active.every(i=>Number.isInteger(i)&&i>=0&&i<g.values.length));}return r;};

for(const mode of ['linear','quadratic','double']){const r=run(mode,'+A@5 +B@5 +C@5 ?C@5','11');eq(r.size,3);eq(r.result,'C');eq(r.collisions,3);}
eq(run('linear','+A@3 +B@3 +C@3 -A@3 ?B@3','11').result,'B');
eq(run('broken','+A@4 +B@4 -A@4 ?B@4','11').result,'NOT FOUND');
let r=run('linear','+A@1 +B@2 +C@3 ?B@2','5');eq(r.capacity,11);eq(r.rehashes,1);eq(r.result,'B');
eq(run('chain','+A@7 +B@7 -A@7 ?B@7','7').result,'B');
eq(run('linear','+A@3 +A@3 ?A@3','11').size,1);
eq(run('linear','+A@3 +B@3 -A@3 +B@3 ?B@3','11').size,1);
eq(run('linear','?Z@0','3').result,'NOT FOUND');
reject(()=>model.run('linear','blah','11'));reject(()=>model.run('linear','+A@3','2'));

// Всички готови UI сценарии трябва да дават валиден trace; проверяваме и syntax на UI.
const ui=html.match(/<script>([\s\S]*?)<\/script>/)[1];
const config=vm.runInNewContext(ui.split("'use strict';")[0]+';Config');
new vm.Script(ui);
for(const mode of config.modes){
    const r=run(mode.id,mode.input,mode.param);
    for(const fr of r.frames)if(fr.diagram)for(const edge of fr.diagram.edges){
        assert.ok(fr.diagram.nodes.includes(edge[0])&&fr.diagram.nodes.includes(edge[1]));
    }
}
console.log(cases+' checks PASS');
