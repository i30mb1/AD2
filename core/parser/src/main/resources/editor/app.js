'use strict'
// Saving, the list of heroes, the page of a hero, the preview and access of people.

// ===== saving =====

let saveTimer = null
let saving = null
let isDirty = false
let saveError = null
let isConflict = false

function touched(path) {
  isDirty = true
  saveError = null
  clearTimeout(saveTimer)
  saveTimer = setTimeout(save, 800)
  refreshCard(path)
  renderBar()
  renderTabs()
  renderPreview()
}

async function save() {
  clearTimeout(saveTimer)
  while (saving) await saving
  if (!isDirty || !S.hero || isConflict) return
  const { hero } = S
  isDirty = false
  const written = Object.entries(S.fields).filter(([path, field]) => !editable(path) || !isEmpty(field.value) || !isEmpty(editable(path).source))
  const fields = Object.fromEntries(written.map(([path, field]) => [path, { value: field.value, confirmed: !!field.confirmed }]))
  saving = api('PUT', heroPath(hero.folder, hero.lang) + '/draft', { revision: hero.draft?.revision || 0, fields })
    .then((result) => {
      hero.draft = result.draft
      saveError = null
      setStatus(hero, result.status)
    })
    .catch((error) => {
      isDirty = true
      saveError = error.message
      if (error.code === 409) conflict()
      else if (error.code === 0 || error.code >= 500) saveTimer = setTimeout(save, 4000)
    })
    .finally(() => { saving = null })
  renderBar()
  await saving
  renderBar()
}

/** True when everything written is on the server. */
async function flush() {
  await save()
  if (!isDirty) return true
  if (!isConflict) toast('Не сохранилось: ' + saveError)
  return false
}

function setStatus(hero, status) {
  S.heroes.find((item) => item.folder === hero.folder).languages[hero.lang] = status
  renderSide()
}

function conflict() {
  isConflict = true
  const { folder, lang } = S.hero
  const showTheirs = async () => {
    closeDialog()
    isConflict = false
    isDirty = false
    await openHero(folder, lang, S.tab)
  }
  const keepMine = async () => {
    closeDialog()
    isConflict = false
    try {
      S.hero.draft = (await api('GET', heroPath(folder, lang))).draft
    } catch (error) {
      toast(error.message)
    }
    await save()
  }
  dialog('Этот текст только что изменил другой человек', [h('p', {}, 'Чей вариант оставить?')], [
    h('button', { onclick: showTheirs }, 'Показать чужой'),
    h('button.primary', { onclick: keepMine }, 'Оставить мой'),
  ], false)
}

window.addEventListener('beforeunload', (event) => {
  if (isDirty || saving) event.preventDefault()
})

// ===== list of heroes =====

function matches(hero) {
  const status = hero.languages[S.lang]
  if (!hero.name.toLowerCase().includes(S.query.trim().toLowerCase())) return false
  switch (S.filter) {
    case 'noguide': return !status.guide
    case 'mine': return status.draft === 'draft' || status.draft === 'returned'
    case 'sent': return status.draft === 'sent'
    case 'stale': return status.stale > 0
    case 'done': return status.verified > 0
    default: return true
  }
}

function heroTag(status) {
  if (status.draft) return h('span.tag.' + STATUS[status.draft][1], {}, STATUS[status.draft][0])
  if (status.stale) return h('span.tag.warn', {}, 'Перепроверить')
  if (status.verified) return h('span.tag.good', { title: 'Проверено текстов' }, '✓ ' + status.verified)
  return !status.guide && h('span.tag', {}, 'нет гайда')
}

function renderShell() {
  $('#app').replaceChildren(
    h('div.top', { id: 'top' }),
    h('aside.side', {},
      h('div.tools', {},
        h('input', { type: 'search', placeholder: 'Найти героя…', 'aria-label': 'Найти героя', oninput: (event) => { S.query = event.target.value; renderSide() } }),
        h('div.switch', { id: 'langs' }),
        h('div.chips', { id: 'filters' })),
      h('div.heroes', { id: 'heroes' })),
    h('main.main.welcome', { id: 'main' }))
}

function renderTop() {
  const done = S.heroes.filter((hero) => hero.languages[S.lang].verified).length
  const sent = S.heroes.flatMap((hero) => ['ru', 'en'].filter((lang) => hero.languages[lang].draft === 'sent').map((lang) => [hero.folder, lang]))
  $('#top').replaceChildren(...[
    h('span.brand', {}, 'AD2'),
    h('span.progress', {}, `Проверено героев: ${done} из ${S.heroes.length} (${S.lang.toUpperCase()})`),
    h('span.grow'),
    S.me.owner && sent.length > 0 && h('button', { onclick: () => go(...sent[0], 'changes') }, 'Проверить', h('span.count', {}, String(sent.length))),
    S.me.owner && h('button', { onclick: openAccess }, 'Доступ для друзей'),
    h('span.progress', {}, S.me.name),
  ].filter(Boolean))
}

function renderSide() {
  renderTop()
  $('#langs').replaceChildren(...[['ru', 'Русский'], ['en', 'English']].map(([lang, name]) => h('button', {
    'aria-pressed': String(S.lang === lang),
    onclick: () => {
      if (S.hero) return go(S.hero.folder, lang, S.tab)
      S.lang = localStorage.lang = lang
      renderSide()
    },
  }, name)))
  $('#filters').replaceChildren(...FILTERS.map(([id, name]) => h('button', { 'aria-pressed': String(S.filter === id), onclick: () => { S.filter = id; renderSide() } }, name)))
  const found = S.heroes.filter(matches)
  $('#heroes').replaceChildren(...found.map((hero) => h('button.hero-row', {
    'aria-current': String(S.hero?.folder === hero.folder),
    onclick: () => go(hero.folder, S.lang, S.tab === 'changes' ? 'guide' : S.tab),
  }, h('img', { src: picture(`heroes/${hero.folder}/minimap.webp`), alt: '', loading: 'lazy' }), h('span.name', {}, hero.name), heroTag(hero.languages[S.lang]) || '')))
  if (!found.length) $('#heroes').append(h('p.nothing', {}, 'Таких героев нет'))
}

function renderWelcome() {
  S.hero = null
  $('#app').classList.remove('in-hero')
  $('#main').className = 'main welcome'
  $('#main').replaceChildren(h('div', {},
    h('h1', {}, `Привет, ${S.me.name}!`),
    h('p.hint', {}, 'Здесь правят гайды и описания героев приложения AD2.'),
    h('ol', {},
      h('li', {}, 'Выберите героя слева. Фильтр «Нет гайда» покажет тех, за кого ещё никто не писал.'),
      h('li', {}, 'Правьте текст прямо на странице, всё сохраняется само. Рядом видно, как это будет на телефоне.'),
      h('li', {}, 'Текст и так хороший? Нажмите «Верно», и он станет проверенным.'),
      h('li', {}, S.me.owner ? 'Друзья присылают правки. Кнопка «Проверить» покажет, что было и что стало, и вы решите, принять ли их.' : 'Когда закончите, нажмите «Отправить на проверку». После неё текст попадёт в приложение.'))))
  renderSide()
}

// ===== navigation =====

async function go(folder, lang, tab) {
  if (S.hero && !(await flush())) return
  location.hash = `/${encodeURIComponent(folder)}/${lang}/${tab}`
}

const openTab = (tab) => { location.hash = `/${encodeURIComponent(S.hero.folder)}/${S.hero.lang}/${tab}` }

async function route() {
  const [folder, lang, name] = location.hash.replace(/^#\/?/, '').split('/').map(decodeURIComponent)
  const tab = TABS.some(([id]) => id === name) ? name : 'guide'
  if (S.hero?.folder === folder && S.hero.lang === lang) {
    S.tab = tab
    renderTabs()
    renderEditor()
    renderPreview()
    return
  }
  if (S.hero && !(await flush())) return
  if (S.heroes.some((hero) => hero.folder === folder)) await openHero(folder, lang === 'en' ? 'en' : 'ru', tab)
  else renderWelcome()
}

async function openHero(folder, lang, tab) {
  try {
    S.hero = await api('GET', heroPath(folder, lang))
  } catch (error) {
    toast(error.message)
    return
  }
  S.lang = localStorage.lang = lang
  S.tab = tab
  S.other = null
  S.references = new Set()
  useFields()
  renderSide()
  renderHero()
}

function useFields() {
  S.fields = clone(S.hero.fields)
  isDirty = false
  saveError = null
}

// ===== hero page =====

function renderHero() {
  $('#app').classList.add('in-hero')
  $('#main').className = 'main'
  S.showPreview = false
  $('#main').replaceChildren(
    h('div.head', {},
      h('div.title', {},
        h('button.back', { onclick: async () => { if (await flush()) location.hash = '/' }, 'aria-label': 'К списку героев' }, '←'),
        h('img', { src: picture(`heroes/${S.hero.folder}/full.webp`), alt: '' }),
        h('div', {}, h('h1', {}, heroInfo().name), h('span.hint', {}, S.hero.lang === 'ru' ? 'Русский текст' : 'Английский текст'))),
      h('div', { id: 'notices' }),
      h('div.tabs', { id: 'tabs', role: 'tablist' })),
    h('div.editor', { id: 'editor' }),
    h('div.preview', { id: 'preview' }),
    h('div.bar', { id: 'bar' }))
  renderNotices()
  renderTabs()
  renderEditor()
  renderPreview()
  renderBar()
}

function renderNotices() {
  const { draft } = S.hero
  const stale = Object.keys(S.fields).filter((path) => S.fields[path].stale && editable(path))
  $('#notices').replaceChildren(...[
    draft?.status === 'returned' && h('p.notice', {}, 'Вернули на доработку' + (draft.comment ? ': ' + draft.comment : '')),
    draft && draft.author !== S.me.name && h('p.notice.info', {}, (draft.status === 'sent' ? 'Прислано на проверку, автор: ' : 'Черновик ещё пишется, автор: ') + draft.author),
    stale.length > 0 && h('p.notice', {}, `После проверки патч изменил ${stale.length} ${plural(stale.length, 'текст', 'текста', 'текстов')}: ${stale.map(fieldName).join(', ')}. До новой проверки приложение показывает текст из игры.`),
  ].filter(Boolean))
}

function renderTabs() {
  const changed = changedPaths()
  $('#tabs').replaceChildren(...TABS.map(([id, name]) => {
    const count = id === 'changes' ? changed.length : changed.filter((path) => tabOf(path) === id).length
    return h('button', { role: 'tab', 'aria-selected': String(S.tab === id), onclick: () => openTab(id) }, name, count > 0 && h('span.count', {}, String(count)))
  }))
}

function renderEditor() {
  const { abilities, talents } = S.hero.source
  const content = {
    guide: () => ['guide', 'items', 'counters', 'tips'].map(renderCard),
    abilities: () => abilities.flatMap((ability) => [
      h('div.ability', {}, h('img', { src: picture(ability.image), alt: '' }), h('h2', {}, ability.name)),
      ...S.hero.editable.map((field) => field.path).filter((path) => path.startsWith(`ability/${ability.key}/`)).map(renderCard),
    ]),
    talents: () => [...talents].reverse().map((talent) => h('div', {},
      h('div.ability', {}, h('h2', {}, `${talent.level} уровень`)),
      h('div.columns', {}, renderCard(`talent/${talent.level}/left`), renderCard(`talent/${talent.level}/right`)))),
    about: () => ['short', 'bio', 'trivia'].map(renderCard),
    changes: renderChanges,
  }
  const editor = $('#editor')
  editor.replaceChildren(...content[S.tab](), S.tab === 'changes' ? '' : renderApproveAll(S.tab))
  editor.scrollTop = 0
  fitAll(editor)
}

function renderBar() {
  const bar = $('#bar')
  if (!bar) return
  const { draft } = S.hero
  const isSent = draft?.status === 'sent' && !isDirty
  const label = saveError ? 'Не сохранено: ' + saveError
    : saving || isDirty ? 'Сохраняю…'
      : isSent ? 'Отправлено, ждёт проверки'
        : draft ? 'Сохранено' : 'Правок нет'
  const togglePreview = () => {
    S.showPreview = !S.showPreview
    $('#preview').classList.toggle('open', S.showPreview)
    renderBar()
  }
  const discard = () => confirmDialog('Удалить черновик?', 'Пропадут все правки этого героя, которые ещё не приняты.', 'Удалить', () => act('DELETE', 'draft', null, 'Черновик удалён'))
  bar.replaceChildren(...[
    h('span.saved' + (saveError ? '.bad' : ''), {}, label),
    h('button.small.ghost.preview-toggle', { onclick: togglePreview }, S.showPreview ? 'К правке' : 'Как на телефоне'),
    h('span.grow'),
    draft && h('button.ghost', { onclick: discard }, 'Удалить черновик'),
    S.me.owner && draft && draft.author !== S.me.name && h('button', { onclick: returnDraft }, 'Вернуть'),
    S.me.owner && (draft || isDirty) && h('button.good', { onclick: accept }, 'Принять в приложение'),
    !S.me.owner && !isSent && (draft || isDirty) && h('button.primary', { onclick: () => act('POST', 'send', () => ({}), 'Отправлено! Можно браться за следующего героя.') }, 'Отправить на проверку'),
  ].filter(Boolean))
}

/** [body] is a function: it is called after the last save, when the revision is known. */
async function act(method, action, body, message) {
  if (method === 'DELETE') {
    clearTimeout(saveTimer)
    isDirty = false
    while (saving) await saving
  } else if (!(await flush())) return
  try {
    S.hero = await api(method, heroPath(S.hero.folder, S.hero.lang) + '/' + action, body?.())
  } catch (error) {
    if (error.code === 409) conflict()
    else toast(error.message)
    return
  }
  useFields()
  setStatus(S.hero, S.hero.status)
  renderHero()
  toast(message)
}

const accept = () => act('POST', 'accept', () => ({ revision: S.hero.draft?.revision || 0 }), 'Принято, файлы приложения обновлены')

function returnDraft() {
  const comment = h('textarea', { rows: 4, 'aria-label': 'Комментарий', placeholder: 'Что поправить?' })
  const send = () => { closeDialog(); act('POST', 'return', () => ({ comment: comment.value }), 'Вернули с комментарием') }
  dialog('Вернуть на доработку', [comment], [h('button.primary', { onclick: send }, 'Вернуть')])
  comment.focus()
}

// ===== preview =====

/** The app draws <b> and <font color>, anything else is shown as text. */
function rich(text) {
  const root = h('span.rich')
  const stack = [root]
  const open = (element) => { stack.at(-1).append(element); stack.push(element) }
  for (const part of (text || '').split(/(<\/?b>|<font color=['"]#[0-9a-fA-F]{6}['"]>|<\/font>)/)) {
    if (part === '<b>') open(h('b'))
    else if (part.startsWith('<font color')) {
      open(h('span'))
      stack.at(-1).style.color = part.match(/#[0-9a-fA-F]{6}/)[0]
    } else if (part === '</b>' || part === '</font>') {
      if (stack.length > 1) stack.pop()
    } else if (part) stack.at(-1).append(part)
  }
  return root
}

/** A text the patch changed is not used until a person checks it again. */
const shownOf = (path) => (S.fields[path]?.stale ? editable(path).source : valueOf(path))

const list = (lines) => h('ul', {}, lines.map((line) => h('li', {}, rich(line))))
const sourceLabel = (path) => (S.fields[path] && !S.fields[path].stale ? h('div.source.good', {}, '✓ Проверено человеком') : h('div.source', {}, 'Dota 2 Wiki'))

function previewSections(path, title) {
  // a heading stays when it has entries or when its parts have them
  const sections = (shownOf(path) || []).filter((section, index, all) => section.entries.length || all[index + 1]?.level > section.level)
  return sections.length > 0 && h('div.box', {}, h('h4', {}, title), sourceLabel(path), sections.map((section) => [
    h('h4.' + (path === 'counters' && section.level === 2 ? 'main-title' : 'part-title'), {}, section.title),
    section.entries.map((entry) => (entry.name
      ? h('div.e', {}, entry.icon && h('img', { src: picture(entry.icon), alt: '' }), h('div', {}, h('b', {}, entry.name), entry.lines.map((line) => h('p', {}, rich(line)))))
      : list(entry.lines))),
  ]))
}

const PREVIEWS = {
  guide: () => {
    const guide = shownOf('guide')
    const content = [
      !isEmpty(guide) && h('div.box', {}, h('h4', {}, 'Советы и сильные стороны'), sourceLabel('guide'), rich(guide.text), h('div.pc', {},
        guide.pros.length > 0 && h('div.pros', {}, h('b', {}, 'Плюсы'), list(guide.pros)),
        guide.cons.length > 0 && h('div.cons', {}, h('b', {}, 'Минусы'), list(guide.cons)))),
      previewSections('tips', 'Советы'),
      previewSections('items', 'Предметы'),
      previewSections('counters', 'Противостояние'),
    ].filter(Boolean)
    return content.length ? content : [h('p.nothing', {}, 'Гайда пока нет. Начните писать, он появится здесь.')]
  },
  abilities: () => S.hero.source.abilities.map((ability) => {
    const value = (part) => shownOf(`ability/${ability.key}/${part}`)
    return h('div.box', {},
      h('div.e', {}, h('img', { src: picture(ability.image), alt: '' }), h('div', {}, h('b', {}, ability.name))),
      rich(value('description')),
      !isEmpty(value('notes')) && list(value('notes')),
      ['scepter', 'shard'].filter(value).map((part) => [h('h4.part-title', {}, FIELDS[part][0]), rich(value(part))]))
  }),
  talents: () => [...S.hero.source.talents].reverse().map(({ level }) => h('div.talent', {},
    h('span', {}, shownOf(`talent/${level}/left`)), h('b', {}, String(level)), h('span', {}, shownOf(`talent/${level}/right`)))),
  about: () => [
    h('div.box', {}, rich(shownOf('short'))),
    h('div.box', {}, h('h4', {}, 'Лор'), rich(shownOf('bio')), !isEmpty(shownOf('trivia')) && list(shownOf('trivia'))),
  ],
}

function renderPreview() {
  const preview = $('#preview')
  const scroll = preview.scrollTop
  preview.replaceChildren(h('p', {}, 'Так увидит игрок'), h('div.phone', {}, (PREVIEWS[S.tab] || PREVIEWS.guide)()))
  preview.scrollTop = scroll
}

// ===== access =====

async function openAccess() {
  let timer
  const body = h('div')
  const name = h('input', { placeholder: 'Имя друга', 'aria-label': 'Имя друга', maxLength: 40 })
  const run = async (method, path, data) => {
    try {
      draw(await api(method, path, data))
      return true
    } catch (error) {
      toast(error.message)
      return false
    }
  }
  const add = async () => { if (await run('POST', 'people', { name: name.value })) name.value = '' }
  const copy = async (link) => {
    try {
      await navigator.clipboard.writeText(link)
      toast('Ссылка скопирована, отправьте её другу')
    } catch {
      dialog('Скопируйте ссылку', [h('input', { value: link, readOnly: true, 'aria-label': 'Ссылка' })])
    }
  }
  const draw = ({ tunnel, people }) => {
    const [color, label] = tunnel.url ? ['good', 'Открыто через интернет'] : tunnel.on ? ['warn', 'Подключаюсь…'] : ['info', 'Только этот компьютер']
    body.replaceChildren(...[
      h('div.row', {}, h('span.tag.' + color, {}, label), h('span.grow'),
        h('button.small' + (tunnel.on ? '' : '.primary'), { onclick: () => run('POST', 'tunnel', { on: !tunnel.on }) }, tunnel.on ? 'Закрыть доступ' : 'Открыть доступ')),
      tunnel.error && h('p.notice', {}, tunnel.error),
      h('p.hint', {}, 'У каждого своя ссылка, она и есть пароль. После перезапуска панели адрес меняется, тогда отправьте ссылку заново.'),
      ...people.filter((person) => !person.owner).map((person) => h('div.person', {}, h('span.name', {}, person.name),
        h('button.small', { disabled: !tunnel.url, title: tunnel.url ? null : 'Сначала откройте доступ', onclick: () => copy(`${tunnel.url}/#key=${person.key}`) }, 'Скопировать ссылку'),
        h('button.small.ghost', { onclick: () => run('DELETE', 'people/' + person.id) }, 'Убрать'))),
    ].filter(Boolean))
    clearTimeout(timer)
    if (tunnel.on && !tunnel.url) timer = setTimeout(() => { if ($('#dialog').open) run('GET', 'people') }, 1000)
  }
  name.addEventListener('keydown', (event) => { if (event.key === 'Enter') add() })
  dialog('Доступ для друзей', [body, h('div.row', {}, name, h('button', { onclick: add }, 'Добавить'))])
  await run('GET', 'people')
}

// ===== start =====

async function login() {
  const key = location.hash.match(/^#key=(.+)$/)?.[1]
  if (!key) return
  await api('POST', 'login', { key })
  // the key must not stay in the address bar and the history
  history.replaceState(null, '', '/')
}

async function refresh() {
  if (document.hidden || isDirty || saving) return
  const result = await api('GET', 'heroes').catch(() => null)
  if (!result || JSON.stringify(result.heroes) === JSON.stringify(S.heroes)) return
  S.heroes = result.heroes
  renderSide()
}

async function start() {
  try {
    await login()
    const { me, heroes } = await api('GET', 'heroes')
    Object.assign(S, { me, heroes })
  } catch (error) {
    $('#app').replaceChildren(h('p.nothing', {}, error.code === 401 ? 'Войти можно только по личной ссылке. Попросите новую у владельца панели.' : 'Не открылось: ' + error.message))
    return
  }
  renderShell()
  renderWelcome()
  window.addEventListener('hashchange', route)
  await route()
  setInterval(refresh, 20000)
}

window.addEventListener('hashchange', () => { if (location.hash.startsWith('#key=')) location.reload() })
start()
