// Node 22+. Stages a new plugin folder. Never starts a server or changes its settings.
import { createHash } from 'node:crypto';
import { mkdir, readFile, writeFile } from 'node:fs/promises';
import { join, resolve } from 'node:path';

const folder = resolve('Kord-Crossplay-0.1.0');
const files = [
  ['Kord-0.1.0.jar', 'https://www.getkord.co.uk/downloads/Kord-0.1.0.jar',
    'KORD_BUILD_SHA256'],
  ['Geyser-Spigot.jar', 'https://download.geysermc.org/v2/projects/geyser/versions/2.13.0/builds/1358/downloads/spigot',
    '464c357ef558d2ce888eccbd999becede5089e9c6126eb51d51379a4aa18187a'],
  ['floodgate-spigot.jar', 'https://download.geysermc.org/v2/projects/floodgate/versions/2.2.5/builds/143/downloads/spigot',
    '139e2cf7fbe5cc58f2533c1fc560395cbf1b7cd304667c6b19537e1486c628f1'],
  ['ViaVersion.jar', 'https://github.com/ViaVersion/ViaVersion/releases/download/5.13.2/ViaVersion-5.13.2.jar',
    '89272f936bc2248a0329a35962f1d8ef56ce0fb4f1bab203ecb6145502f4dc00']
];
const digest = bytes => createHash('sha256').update(bytes).digest('hex');
const local = process.argv.includes('--local');
async function download(url) {
  const response = await fetch(url, {
    signal: AbortSignal.timeout(120000),
    headers: {'User-Agent': 'Kord-crossplay/0.1 (https://www.getkord.co.uk)'}
  });
  if (!response.ok) throw Error('Download failed with HTTP ' + response.status + ' at ' + url);
  return Buffer.from(await response.arrayBuffer());
}
const verified = [];
for (const [name,url,expected] of files) {
  if (!/^[a-f0-9]{64}$/.test(expected)) throw Error('Run node site/prepare.mjs to generate the release script first.');
  const data = local && name.startsWith('Kord-') ? await readFile(join('target',name)) : await download(url);
  if (digest(data) !== expected) throw Error(name + ' did not match the expected SHA-256. No files were installed.');
  console.log('Verified', name);
  verified.push([name,data]);
}
// Check all downloads first. Fail if the output directory already exists.
await mkdir(folder);
await mkdir(join(folder,'plugins'));
for (const [name,bytes] of verified) await writeFile(join(folder,'plugins',name),bytes,{flag:'wx'});
await writeFile(join(folder,'SHA256SUMS'), files.map(([name,,hash]) => hash + '  plugins/' + name + '\n').join(''));
await writeFile(join(folder,'README.txt'), [
  'Kord 0.1.0 • Paper crossplay plugin kit',
  'For a single Paper server. Do not duplicate existing plugins or install these on a proxy.',
  '1. With the server stopped, copy the four JARs into its plugins folder.',
  '2. Start once to generate settings, then stop. Keep online-mode enabled.',
  '3. Check plugins/Geyser-Spigot/config.yml and set auth-type to floodgate.',
  '4. Check the configured Bedrock listener and host networking. The usual port is 19132.',
  '5. Start Paper. Run /kord status and /kord inspect <name> as an operator.',
  '6. Confirm a Java and a Bedrock player can join. Review checks in monitor mode before rollout.',
  'Setup: https://www.getkord.co.uk/#crossplay',
  'Current bridge requirements: https://geysermc.org/wiki/geyser/supported-versions/',
  'Geyser and Floodgate: https://geysermc.org/   ViaVersion: https://viaversion.com/'
].join('\n') + '\n');
console.log('Ready in',folder,'• See README.txt.');
