const examples = {
  combat: ['Out-of-reach hits', 'Kord measures the distance from a player’s eyes to the target’s hitbox. It allows for latency and weapon range, then cancels attacks that reach too far.', 'River • Reach • 5.12 blocks, limit 3.24 (blocked)'],
  movement: ['Flight and speed', 'Kord tracks how far a player travels over several ticks. It checks for unsupported flight and allows time for knockback, teleports and normal jumps.', 'Rook • Flight • ascent (blocked)'],
  freecam: ['Actions behind walls', 'A detached camera can see around a corner. Kord checks the action from the player’s real eye position and blocks interactions with fully obstructed targets.', 'Echo • Freecam • block behind collision shape (blocked)'],
  building: ['Impossible mining speed', 'Kord compares mining time with the server’s break speed for the block and tool. Separate limits cover bursts of placements, breaks and inventory clicks.', 'Juniper • FastBreak • insufficient mining time (blocked)'],
  bots: ['Coordinated bursts', 'Address and server-wide limits slow login floods. Kord also checks for repeated messages and matching text sent by multiple players in a short window.', 'Bot guard • 12 logins, 5 chat messages flagged in 5s (enforce)']
};
const tabs = [...document.querySelectorAll('[role=tab]')];
const panel = document.querySelector('#example');
function select(tab) {
  for (const other of tabs) {
    other.setAttribute('aria-selected', String(other === tab));
    other.tabIndex = other === tab ? 0 : -1;
  }
  const [heading, description, alert] = examples[tab.id];
  panel.setAttribute('aria-labelledby', tab.id);
  panel.querySelector('h3').textContent = heading;
  panel.querySelector('p').textContent = description;
  panel.querySelector('samp span').textContent = alert;
}
tabs.forEach((tab,i) => {
  tab.addEventListener('click', () => select(tab));
  tab.addEventListener('keydown', e => {
    const index = {ArrowRight:i+1,ArrowDown:i+1,ArrowLeft:i-1,ArrowUp:i-1,Home:0,End:tabs.length-1}[e.key];
    if (index === undefined) return;
    e.preventDefault();
    const next = tabs[(index + tabs.length) % tabs.length];
    select(next);
    next.focus();
  });
});
const menu = document.querySelector('.menu');
function toggle(open) {
  menu.setAttribute('aria-expanded', String(open));
  document.querySelector('.links').classList.toggle('open',open);
}
menu.addEventListener('click', () => toggle(menu.getAttribute('aria-expanded') === 'false'));
document.addEventListener('click', event => { if (!menu.contains(event.target)) toggle(false); });
document.addEventListener('keydown', event => {
  if (event.key === 'Escape' && menu.getAttribute('aria-expanded') === 'true') {
    toggle(false);
    menu.focus();
  }
});
const notice = document.querySelector('#notice');
document.querySelectorAll('[data-copy]').forEach(copy => {
  let timeout;
  copy.addEventListener('click', async () => {
    try {
      await navigator.clipboard.writeText(copy.dataset.copy);
      notice.textContent = 'Command copied';
      copy.querySelector('use').setAttribute('href', '#tick');
    } catch {
      const selection = window.getSelection();
      selection.selectAllChildren(copy.querySelector('code'));
      notice.textContent = 'Command selected. Copy it to your clipboard.';
    }
    clearTimeout(timeout);
    timeout = setTimeout(() => {
      notice.textContent = '';
      copy.querySelector('use').setAttribute('href', '#copy');
    }, 2400);
  });
});
