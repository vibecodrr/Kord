import { execFileSync } from 'node:child_process';
import { delimiter, join } from 'node:path';
import { writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import './catalogue.mjs';

const root = fileURLToPath(new URL('../', import.meta.url));
const classes = join(root,'target','classes');
const tools = join(root,'target','replay');
execFileSync('javac',['-proc:none','-cp',classes,'-d',tools,join(root,'tools','GenerateReplay.java')]);
const output = execFileSync('java',['-cp',[classes,tools].join(delimiter),'uk.co.getkord.GenerateReplay'],{encoding:'utf8'});
const replay = JSON.parse(output);
if (replay.bot.java.at(-1).verdict !== 'HOLD' || replay.bot.bedrock.at(-1).verdict !== 'HOLD' ||
    replay.duel.java.at(-1).verdict !== 'NONE' || replay.tracking.java.at(-1).verdict !== 'AIM_REVIEW') {
  throw new Error('Unexpected detector behaviour in demo cases');
}
writeFileSync(new URL('./public/replays.json',import.meta.url),output.replaceAll('\r',''));
