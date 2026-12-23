'use strict';
const fs = require('node:fs');
const vm = require('node:vm');
const assert = require('node:assert/strict');
const html = fs.readFileSync(__dirname + '/linear-structures.html', 'utf8');
const model = vm.runInNewContext(html.match(/<script id="linear-model">([\s\S]*?)<\/script>/)[1] + '\nModel');
let cases = 0;
function eq(actual, expected) {
    assert.deepEqual(JSON.parse(JSON.stringify(actual)), expected);
    cases++;
}
function rejects(run) { assert.throws(run); cases++; }
// DynamicArrayTest: 1 shift при insert, 2 при remove; отделно copy при resize.
const original = model.arrayStart();
let a = model.array(original, 'insert', 1, 'B');
eq(a.state, {items:['A','B','C'],capacity:4});
eq(a.shifts, 1); eq(a.copies, 0);
eq(original, {items:['A','C'],capacity:4}); // Undo не мутира предишното състояние.
a = model.array(a.state, 'remove', 0);
eq(a.state.items, ['B','C']); eq(a.shifts, 2); eq(a.result, 'A');
a = model.array({items:['10','20'],capacity:2}, 'add', 0, '30');
eq(a.state, {items:['10','20','30'],capacity:4}); eq(a.copies, 2); eq(a.shifts, 0);
a = model.array({items:['A','B'],capacity:2}, 'insert', 0, 'X');
eq(a.state.items, ['X','A','B']); eq(a.copies, 2); eq(a.shifts, 2);
eq(model.array(a.state,'get',2).result,'B'); eq(model.array(a.state,'get',2).reads,1);
eq(model.array({items:['A'],capacity:2},'remove',0).state.items,[]);
rejects(()=>model.array(original,'get',2)); rejects(()=>model.array(original,'insert',3,'X'));
rejects(()=>model.array(original,'insert',0,' ')); rejects(()=>model.array(original,'get',1.5));
rejects(()=>model.array({items:Array(16).fill('X'),capacity:16},'add',0,'X'));
// DoublyLinkedListTest: known node vs index; counter не включва head/tail assignments.
const start = model.linkedStart();
let l = model.linked(start,'known',0,2);
eq(l.state.nodes.map(n=>n.value),['A','C']); eq(l.hops,0); eq(l.relinks,2); eq(l.result,'B');
eq(start.nodes.map(n=>n.value),['A','B','C']);
l = model.linked(start,'index',1);
eq(l.path,[3,2]); eq(l.hops,1); eq(l.relinks,2); eq(l.state.nodes.map(n=>n.value),['A','C']);
rejects(()=>model.linked(l.state,'known',0,2));
const twenty={nodes:Array.from({length:20},(_,i)=>({id:i+1,value:String(i)})),nextId:21};
eq(model.linked(twenty,'get',7).hops,7); eq(model.linked(twenty,'get',18).hops,1);
eq(model.linked(start,'index',0).relinks,1); eq(model.linked(start,'index',2).relinks,1);
l=model.linked({nodes:[{id:1,value:'A'}],nextId:2},'known',0,1);
eq(l.state.nodes,[]);eq(l.relinks,0);
l=model.linked(l.state,'first',0,0,'X');eq(l.state.nodes,[{id:2,value:'X'}]);eq(l.relinks,0);
l=model.linked(l.state,'last',0,0,'Y');eq(l.state.nodes.map(n=>n.value),['X','Y']);eq(l.relinks,1);
rejects(()=>model.linked(start,'get',-1)); rejects(()=>model.linked(start,'known',0,99));
// CircularArrayDequeTest: физически wrap, grow в логически ред, FIFO и LIFO.
let d=model.dequeStart();
const initial=d;
for(const v of ['1','2','3'])d=model.deque(d,'addLast',v).state;
eq(d.cells,['1','2','3']);eq(initial.cells,[null,null,null]);
let op=model.deque(d,'removeFirst');eq(op.result,'1');d=op.state;eq(d.head,1);
d=model.deque(d,'addLast','4').state;eq(d.cells,['4','2','3']);eq(model.logical(d),['2','3','4']);
op=model.deque(d,'addFirst','0');eq(op.copies,3);d=op.state;
eq(d.cells,['2','3','4',null,null,'0']);eq(d.head,5);eq(model.logical(d),['0','2','3','4']);
eq(model.deque(d,'peekFirst').result,'0');eq(model.deque(d,'peekLast').result,'4');
for(const v of ['0','2','3','4']){op=model.deque(d,'removeFirst');eq(op.result,v);d=op.state;}
eq(d.size,0);rejects(()=>model.deque(d,'removeFirst')); rejects(()=>model.deque(d,'peekLast'));
for(const v of ['first','second','third'])d=model.deque(d,'addLast',v).state;
for(const v of ['third','second','first']){op=model.deque(d,'removeLast');eq(op.result,v);d=op.state;}
eq(d.size,0);
eq(model.logical(model.deque(d,'addFirst','X').state),['X']);
// IndexedSnapshotTradeOffTest: независими очаквания, включително odd/even и празен вход.
for(const [n,hops,total] of [[0,0,0],[1,0,1],[2,0,2],[3,1,4],[4,2,6],[5,4,9],[1000,249500,250500],[10000,24995000,25005000]]){
    eq(model.snapshot(n),{array:n,hops,linked:total});
}
rejects(()=>model.snapshot(-1));rejects(()=>model.snapshot(10001));rejects(()=>model.snapshot(NaN));
console.log(cases+' model assertions PASS — array, linked list, deque, snapshot, invalid inputs');
