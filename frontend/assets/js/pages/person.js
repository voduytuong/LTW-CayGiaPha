import { initMemberLayout } from '../core/layout.js';
import { api } from '../core/api.js';
import { showConfirm } from '../core/ui.js';
import { familyContext, reportError } from './person-common.js';
import { render } from './person-profile.js';
import { editor } from './person-form.js';

const $ = (id) => document.getElementById(id);
const edit = document.querySelector('[data-edit="personal"]');
const remove = $('remove');

async function start() {
  const { user, membership } = await initMemberLayout();
  const ctx = await familyContext(user, membership);
  document.querySelectorAll('a[href="persons.html"]').forEach((a) => (a.href = ctx.listLink));
  const id = new URLSearchParams(location.search).get('id');
  if (!id) {
    $('missing').hidden = false;
    return;
  }
  let person = await api.get('/persons/' + encodeURIComponent(id));
  render(person, ctx);
  const open = editor(ctx, (saved, media) => {
    person = saved;
    render(saved, ctx, media);
  });
  edit.addEventListener('click', () => open(person));
  remove.addEventListener('click', async () => {
    if (!(await showConfirm('Hồ sơ sẽ bị xóa.', 'Xóa ' + person.fullName + '?', 'Xóa hồ sơ')))
      return;
    remove.disabled = true;
    try {
      await api.delete('/persons/' + person.id);
      location.assign(ctx.listLink);
    } catch (error) {
      remove.disabled = false;
      reportError(error);
    }
  });
}

start().catch((error) => {
  $('missing').hidden = false;
  reportError(error);
});
