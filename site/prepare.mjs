import { readFileSync, writeFileSync, mkdirSync, copyFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { fileURLToPath } from 'node:url';
import { join } from 'node:path';
import './art.mjs';

const root = fileURLToPath(new URL('../',import.meta.url));
const target = join(root,'site','public','downloads');
const filename = 'Kord-0.1.0.jar';
const path = join(root, 'target', filename);
const hash = createHash('sha256').update(readFileSync(path)).digest('hex');
const line = hash + '  ' + filename + '\n';
mkdirSync(target, {recursive:true});
writeFileSync(path + '.sha256', line);
copyFileSync(path, join(target, filename));
copyFileSync(path + '.sha256', join(target, filename + '.sha256'));
copyFileSync(join(root,'src','main','resources','config.yml'), join(target,'config.yml'));
console.log(line.trim());
