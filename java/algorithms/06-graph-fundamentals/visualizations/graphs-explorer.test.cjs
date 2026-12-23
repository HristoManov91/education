// Чист модел от HTML: независими fixtures и гранични случаи; без DOM/npm.
'use strict';
const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const html=fs.readFileSync(__dirname+'/'+__filename.split(/[\\/]/).at(-1).replace('.test.cjs','.html'),'utf8');
const model=vm.runInNewContext(html.match(/<script id="model">([\s\S]*?)<\/script>/)[1]+'\nModel');
let cases=0;
const eq=(a,b)=>{assert.deepEqual(JSON.parse(JSON.stringify(a)),JSON.parse(JSON.stringify(b)));cases++;};
const reject=(fn)=>{assert.throws(fn);cases++;};
const run=(...args)=>{const r=model.run(...args);assert.ok(r.frames.length);cases++; for(const f of r.frames){assert.ok(typeof f.message==='string'&&Array.isArray(f.groups));for(const g of f.groups)assert.ok(g.active.every(i=>Number.isInteger(i)&&i>=0&&i<g.values.length));}return r;};

const graph='A B C D E F; A-B A-C B-D C-D D-E E-C E-F';
let r=run('bfs',graph,'A F');eq(r.order,['A','B','C','D','E','F']);eq(r.distance,3);eq(r.inspections,14);
eq(run('bfs','A B X; A-B','A X').path,[]);
eq(run('bfs','A;','A A').distance,0);
eq(run('dfs','A B C D; A-B A-C B-D C-D','A').order,['A','B','D','C']);
eq(run('components','A B C D E; A-B B-C D-E','').components,[['A','B','C'],['D','E']]);
eq(run('components','A B;','').components,[['A'],['B']]);
eq(run('cycle','A B C; A-B B-C C-A','').cycle,true);
eq(run('cycle','A B C; A-B B-C A-C','').cycle,false);
eq(run('directed','A B; A-B','B A').distance,-1);
reject(()=>model.run('bfs','A B; A-X','A'));reject(()=>model.run('dfs','A;','Z'));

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
