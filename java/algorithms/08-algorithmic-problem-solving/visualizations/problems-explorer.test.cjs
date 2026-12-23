// Чист модел от HTML: независими fixtures и гранични случаи; без DOM/npm.
'use strict';
const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const html=fs.readFileSync(__dirname+'/'+__filename.split(/[\\/]/).at(-1).replace('.test.cjs','.html'),'utf8');
const model=vm.runInNewContext(html.match(/<script id="model">([\s\S]*?)<\/script>/)[1]+'\nModel');
let cases=0;
const eq=(a,b)=>{assert.deepEqual(JSON.parse(JSON.stringify(a)),JSON.parse(JSON.stringify(b)));cases++;};
const reject=(fn)=>{assert.throws(fn);cases++;};
const run=(...args)=>{const r=model.run(...args);assert.ok(r.frames.length);cases++; for(const f of r.frames){assert.ok(typeof f.message==='string'&&Array.isArray(f.groups));for(const g of f.groups)assert.ok(g.active.every(i=>Number.isInteger(i)&&i>=0&&i<g.values.length));}return r;};

eq(run('two','-3 1 4 7 12','8').result,[1,7]);eq(run('two','1 2 3','8').result,null);
eq(run('window','eceba','2').result,'ece');eq(run('window','abc','0').result,'');
eq(run('prefix','2 5 -1 4','1 3').result,8);eq(run('prefix','2 5 -1 4','0 3').result,10);
eq(run('backtrack','A B C','2').result,[['A','B'],['A','C'],['B','C']]);
eq(run('backtrack','A B','0').result,[[]]);
let r=run('fib','20','');eq(r.result,6765);eq(r.frames.at(-1).metrics.tableStates,21);eq(run('fib','0','').result,0);
eq(run('coins','1 3 4','6').result,2);eq(run('coins','2','3').result,-1);
eq(run('ways','1 2 5','5').result,4);eq(run('ways','1 2','0').result,1);
eq(run('lcs','ABCBDAB','BDCABA').result.length,4);eq(run('lcs','','ABC').result,'');
eq(run('lis','10 9 2 5 3 7 101 18','').result.length,4);eq(run('lis','','').result,[]);
eq(run('subset','3 34 4 12 5 2','9').result,true);eq(run('subset','3 34 4 12 5 2','30').result,false);eq(run('subset','3','6').result,false);
eq(run('matrix','40 20 30 10 30','').result,26000);eq(run('matrix','2 3','').result,0);
reject(()=>model.run('two','2 1','3'));reject(()=>model.run('prefix','1 2','0 2'));reject(()=>model.run('coins','0 2','5'));reject(()=>model.run('matrix','0 3',''));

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
