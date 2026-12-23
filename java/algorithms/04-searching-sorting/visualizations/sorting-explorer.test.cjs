// Чист модел от HTML: независими fixtures и гранични случаи; без DOM/npm.
'use strict';
const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const html=fs.readFileSync(__dirname+'/'+__filename.split(/[\\/]/).at(-1).replace('.test.cjs','.html'),'utf8');
const model=vm.runInNewContext(html.match(/<script id="model">([\s\S]*?)<\/script>/)[1]+'\nModel');
let cases=0;
const eq=(a,b)=>{assert.deepEqual(JSON.parse(JSON.stringify(a)),JSON.parse(JSON.stringify(b)));cases++;};
const reject=(fn)=>{assert.throws(fn);cases++;};
const run=(...args)=>{const r=model.run(...args);assert.ok(r.frames.length);cases++; for(const f of r.frames){assert.ok(typeof f.message==='string'&&Array.isArray(f.groups));for(const g of f.groups)assert.ok(g.active.every(i=>Number.isInteger(i)&&i>=0&&i<g.values.length));}return r;};

eq(run('linear','1 2 2 2 5 9','2').index,1);
eq(run('first','1 2 2 2 5 9','2').index,1);
eq(run('first','1 2 2 2 5 9','9').index,5);
eq(run('binary','','0').index,-1);
eq(run('binary','1 2 3 4','-1').comparisons,2);
reject(()=>model.run('first','2 1','1'));
const expected=[0,1,2,3,4,4,5,6,7,8,9];
for(const mode of ['insertion','merge','quick']){eq(run(mode,'7 1 9 4 4 2 8 0 5 3 6','').values,expected);eq(run(mode,'','').values,[]);eq(run(mode,'4 4 4','').values,[4,4,4]);}
eq(run('insertion','5 4 3 2 1','').comparisons,10);
eq(run('merge','5 4 3 2 1','').aux,5);
for(const mode of ['insertion','merge','count','radix']){const r=run(mode,'4 1 4 2 4','8');eq(r.values,[1,2,4,4,4]);eq(r.ids,[1,3,0,2,4]);}
eq(run('count','4 2 2 8 3 3 1','8').values,[1,2,2,3,3,4,8]);
eq(run('radix','170 45 75 90 802 24 2 66 5 1000','').values,[2,5,24,45,66,75,90,170,802,1000]);
reject(()=>model.run('count','1 5 9','5'));reject(()=>model.run('radix','10 -2 30',''));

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
