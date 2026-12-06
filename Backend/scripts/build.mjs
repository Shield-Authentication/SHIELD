import {mkdirSync,readFileSync,writeFileSync} from 'node:fs';
mkdirSync('dist/server',{recursive:true});
const extension=readFileSync('worker/connected.js','utf8').replaceAll('export async function','async function');
const generator=readFileSync('worker/generator.js','utf8').replaceAll('export async function','async function');
const main=readFileSync('worker/index.js','utf8').replace(/^import [^\r\n]*(connected|generator)[^\r\n]*\r?\n/gm,'');
writeFileSync('dist/server/index.js','const {connectedRoutes,seedExamples}=(()=>{\n'+extension+'\nreturn {connectedRoutes,seedExamples};})();\nconst {generatorRoutes,saveGeneratorPin}=(()=>{\n'+generator+'\nreturn {generatorRoutes,saveGeneratorPin};})();\n'+main);
