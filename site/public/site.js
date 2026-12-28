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
