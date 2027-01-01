import { readFileSync, writeFileSync, mkdirSync, copyFileSync, existsSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { fileURLToPath } from 'node:url';
import { join } from 'node:path';
import './art.mjs';
import './generate.mjs';

const root = fileURLToPath(new URL('../',import.meta.url));
const target = join(root,'site','public','downloads');
const filename = 'Kord-0.2.2.jar';
const path = join(root, 'target', filename);
const hash = createHash('sha256').update(readFileSync(path)).digest('hex');
const line = hash + '  ' + filename + '\n';
mkdirSync(target, {recursive:true});
writeFileSync(path + '.sha256', line);
copyFileSync(path, join(target, filename));
copyFileSync(path + '.sha256', join(target, filename + '.sha256'));
copyFileSync(join(root,'src','main','resources','config.yml'), join(target,'config.yml'));
copyFileSync(join(root,'presets','overworld-anti-xray.yml'), join(target,'overworld-anti-xray.yml'));
const setup = readFileSync(join(root,'tools','prepare-crossplay.mjs'),'utf8');
writeFileSync(join(target,'kord-crossplay.mjs'),setup.replace('KORD_BUILD_SHA256',hash));
console.log(line.trim());

// Keep old download links valid when deploying from a clean checkout.
if (process.argv.includes('--with-archive')) for (const [name,pinned] of [
  ['Kord-0.2.1.jar','0e4da597a9cb74e3307214e574027500a93c0cc81ab226ce13fcd1aa21bc1b33'],
  ['Kord-0.1.0.jar','285ee1bfcf7434b9a26ded4a198f50aba2b6a29082382e3693d716be158c907b'],
  ['Kord-0.2.0.jar','54ca06708beef66d0a4c089c49c668194b2006b35b686176d67366cc7d32a89e']
]) {
  const file = join(target, name);
  if (!existsSync(file)) {
    const response = await fetch('https://getkord.co.uk/downloads/' + name, {signal: AbortSignal.timeout(20000)});
    if (!response.ok) throw Error('Restore ' + name + ' from a verified archive before deploying');
    const bytes = Buffer.from(await response.arrayBuffer());
    if (createHash('sha256').update(bytes).digest('hex') !== pinned) throw Error('Unexpected archive download');
    writeFileSync(file,bytes,{flag:'wx'});
  }
  if (createHash('sha256').update(readFileSync(file)).digest('hex') !== pinned) throw Error('Incorrect archive digest');
  writeFileSync(file+'.sha256',pinned+'  '+name+'\n');
}
