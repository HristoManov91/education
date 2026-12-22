import a from './1.txt?raw'
import b from './2.txt?raw'
import c from './3.txt?raw'
export const titles=['Алгоритмична сложност','Избор на колекция','Как работи HashMap']
export const lessons=[
{desc:'Big-O и цената на търсенето',text:a,path:'algorithms/01-algorithmic-thinking-complexity',api:'ArrayList',
body:'При n поръчки и m кода проверката с ArrayList.contains може да сравни n × m двойки. Ако m остава постоянно, растежът по n е линеен. При m = n става квадратичен. Big-O е горна граница. Винаги уточнявай какво броиш и за кой случай.',
code:'int missing = 0;\nfor (long id : orders) {\n    if (!catalog.contains(id)) missing++;\n}',task:'Ако всички кодове липсват и удвоиш само броя поръчки, колко пъти повече сравнения ще има?',solution:'2',why:'2n × m е два пъти n × m. При удвояване и на m множителят става 4.'},
{desc:'ArrayList, HashSet, TreeSet или HashMap',text:b,path:'collections/sequenced-collections',api:'HashSet',
body:'Пази сканиранията в ArrayList, ако редът и повторенията имат значение. Използвай HashSet за много проверки за принадлежност без изискване за ред. За m входни кода отделяш O(m) допълнителна памет. За едно търсене обхождането често е по-просто.',
code:'var ids = List.of(7, 3, 7, 5);\nvar unique = new HashSet<>(ids);\nSystem.out.println(unique.size());',task:'Какво число отпечатва кодът?',solution:'3',why:'Множеството съдържа 7, 3 и 5. Повторението на 7 не добавя нов елемент.'},
{desc:'Ключове, кофи и колизии',text:c,path:'algorithms/03-hashing',api:'HashMap',
body:'HashMap свързва ключ със стойност. Различни ключове могат да попаднат в една кофа. При добър hashCode и евтини сравнения очакваме O(1) за get и put. Избягвай промени в полетата, които участват в equals и hashCode, докато ключът е в речника.',
code:'var price = new HashMap<Integer, Integer>();\nprice.put(5, 12);\nprice.put(9, 20);\nprice.put(5, 15);\nSystem.out.println(price.get(5));',task:'Какво число ще видиш на конзолата?',solution:'15',why:'Повторният put за ключ 5 заменя 12 с 15. Ключ 9 запазва своята цена.'}]
export const qs=[
['За всеки от n реда проверяваш точно 7 полета. Какъв е порядъкът?',['Θ(n²)','Θ(n)','Θ(log n)'],1,'Броят проверки е 7n. Множителят 7 е постоянен.'],
['Как се променя log₂ n при удвояване на n?',['Удвоява се','Нараства с n','Нараства с 1'],2,'log₂(2n) = 1 + log₂ n.'],
['Имаш 40 поръчки и ArrayList от 50 кода. Търсиш всеки код на поръчка докрай и всички липсват. Колко елемента проверяваш общо?',['2 000','90','50'],0,'Всяка поръчка изисква 50 проверки.'],
['Пазиш хронология на събития с повторения и четеш по индекс. Какво избираш?',['HashMap','HashSet','ArrayList'],2,'Списъкът пази последователността и повторенията.'],
['Коя структура поддържа уникални числа в естествен ред?',['TreeSet','ArrayList','HashSet'],0,'TreeSet поддържа сортиран ред.'],
['Трябват ти много проверки за принадлежност без ред. Кой избор обичайно дава очаквано O(1) търсене?',['ArrayList','HashSet','TreeSet'],1,'HashSet разчита на добро хеширане. Изграждането също има цена.'],
['Два различни ключа имат един и същ hashCode. Какво следва?',['Винаги са равни','Проверяваме равенството','Вторият винаги заменя първия'],1,'Съвпадение на хешовете не доказва равенство.'],
['Какво връща map.get(7) след put(7, 10) и put(7, 25)?',['25','10','35'],0,'Вторият запис заменя стойността за същия ключ.'],
['Кой избор е подходящ за ключ на HashMap?',['Обект с променящ се hashCode','Масив с очаквано равенство по съдържание','Непроменяем String идентификатор'],2,'String има стабилно равенство по съдържание. Масивите използват идентичност по подразбиране.']]

import extra from './extra.json'
import paths from './paths.json'
titles[1]='Линейни структури и колекции'
lessons[1].path='algorithms/'+paths[1]
lessons[1].body+=' При опашка FIFO първи излиза най-старият елемент. При стек LIFO излиза последният. ArrayDeque поддържа и двата режима. Свързан списък изисква обхождане до произволен индекс.'
for(const [title,desc,text,code,task,solution,why,api,questions] of extra as any[]){
 titles.push(title)
 lessons.push({desc,text,code,task,solution,why,api,path:'algorithms/'+paths[lessons.length]})
 qs.push(...questions)
}
