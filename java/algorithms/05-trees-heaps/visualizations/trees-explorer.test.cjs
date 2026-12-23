// Чист модел от HTML: независими fixtures и гранични случаи; без DOM/npm.
'use strict';
const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const html=fs.readFileSync(__dirname+'/'+__filename.split(/[\\/]/).at(-1).replace('.test.cjs','.html'),'utf8');
const model=vm.runInNewContext(html.match(/<script id="model">([\s\S]*?)<\/script>/)[1]+'\nModel');
let cases=0;
const eq=(a,b)=>{assert.deepEqual(JSON.parse(JSON.stringify(a)),JSON.parse(JSON.stringify(b)));cases++;};
const reject=(fn)=>{assert.throws(fn);cases++;};
const run=(...args)=>{const r=model.run(...args);assert.ok(r.frames.length);cases++; for(const f of r.frames){assert.ok(typeof f.message==='string'&&Array.isArray(f.groups));for(const g of f.groups)assert.ok(g.active.every(i=>Number.isInteger(i)&&i>=0&&i<g.values.length));}return r;};

let r=run('bst','+8 +3 +12 +1 +6 +10 +14','');eq(r.inorder,[1,3,6,8,10,12,14]);eq(r.preorder,[8,3,1,6,12,10,14]);eq(r.postorder,[1,6,3,10,14,12,8]);
eq(run('bst','+8 +3 +12 +1 +6 +10 +14 +13 -1 -14 -8','').inorder,[3,6,10,12,13]);
eq(run('bst','+1 +2 +3 +4 +5','').height,5);
for(const input of ['+30 +20 +10','+10 +20 +30','+30 +10 +20','+10 +30 +20']){r=run('avl',input,'');eq(r.root,20);eq(r.height,2);eq(r.inorder,[10,20,30]);}
eq(run('avl','+1 +2 +3 +4 +5 +6 +7 -1 -2 -3','').inorder,[4,5,6,7]);
eq(run('bst','+8 +8 -8','').inorder,[]);
r=run('minheap','9 2 7 1 5 3 poll poll poll poll poll poll','');eq(r.heap,[]);eq(r.removed,9);
r=run('maxheap','4 10 7 poll','');eq(r.removed,10);eq(r.heap[0],7);
reject(()=>model.run('minheap','poll',''));reject(()=>model.run('bst','8',''));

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
