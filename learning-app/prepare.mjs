import fs from 'node:fs'
import MarkdownIt from 'markdown-it'
const paths=JSON.parse(fs.readFileSync('paths.json'))
if(!fs.existsSync("../java/algorithms")&&fs.existsSync("chapters.json"))process.exit(0)
const md=new MarkdownIt({html:false,linkify:false})
const chapters=paths.map(p=>{
 const base='https://github.com/HristoManov91/education/blob/main/java/algorithms/'+p+'/'
 return md.render(fs.readFileSync('../java/algorithms/'+p+'/README.md','utf8')).replace(/href="([^"]+)"/g,(_,href)=>'target="_blank" rel="noopener" href="'+new URL(href,base+'README.md').href+'"')
})
fs.writeFileSync('chapters.json',JSON.stringify(chapters))
