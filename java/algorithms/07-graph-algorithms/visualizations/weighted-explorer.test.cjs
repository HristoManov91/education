// Чист модел от HTML: независими fixtures и гранични случаи; без DOM/npm.
'use strict';
const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const html=fs.readFileSync(__dirname+'/'+__filename.split(/[\\/]/).at(-1).replace('.test.cjs','.html'),'utf8');
const model=vm.runInNewContext(html.match(/<script id="model">([\s\S]*?)<\/script>/)[1]+'\nModel');
let cases=0;
const eq=(a,b)=>{assert.deepEqual(JSON.parse(JSON.stringify(a)),JSON.parse(JSON.stringify(b)));cases++;};
const reject=(fn)=>{assert.throws(fn);cases++;};
const run=(...args)=>{const r=model.run(...args);assert.ok(r.frames.length);cases++; for(const f of r.frames){assert.ok(typeof f.message==='string'&&Array.isArray(f.groups));for(const g of f.groups)assert.ok(g.active.every(i=>Number.isInteger(i)&&i>=0&&i<g.values.length));}return r;};

const g='A B C D; A-B:4 A-C:1 C-B:2 B-D:1 C-D:7';
eq(run('dijkstra',g,'A').distances.D,4);eq(run('bellman',g,'A').distances.D,4);
eq(run('dijkstra','A B C D; A-D:10 A-B:2 B-C:2 C-D:2','A').distances.D,6);
eq(run('bellman','A B C; A-B:5 A-C:2 C-B:-10','A').distances.B,-8);
reject(()=>model.run('dijkstra','A B; A-B:-1','A'));
eq(run('bellman','A B C; A-B:1 B-C:-3 C-A:1','A').negative,true);
eq(run('bellman','A B X Y; A-B:2 X-Y:-3 Y-X:1','A').negative,false);
let r=run('mst','A B C D; A-B:1 B-C:2 A-C:4 C-D:1 B-D:5','');eq(r.total,4);eq(r.spanning,true);eq(r.selected.length,3);
r=run('mst','A B C D; A-B:1 C-D:2','');eq(r.total,3);eq(r.spanning,false);
const j='A B C D; A-B:4 A-C:1 C-B:-2 B-C:3 B-D:2 C-D:5 D-A:3';
r=run('johnson',j,'');eq(r.matrix.A.D,1);eq(r.matrix.C.B,-2);for(const v of ['A','B','C','D'])eq(r.matrix[v],model.run('bellman',j,v).distances);
reject(()=>model.run('johnson','A B C; A-B:1 B-C:-3 C-A:1',''));reject(()=>model.run('dijkstra','A B; A-X:2','A'));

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
