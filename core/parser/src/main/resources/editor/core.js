'use strict'
// Helpers, words and the state of the panel. editors.js draws fields, app.js draws the rest.

// ===== helpers =====

const $ = (selector) => document.querySelector(selector)

/** h('div.card', {onclick}, child, …): text children are always text, never html. */
function h(tag, props, ...children) {
  const [name, ...classes] = tag.split('.')
  const element = document.createElement(name)
  if (classes.length) element.className = classes.join(' ')
  for (const [key, value] of Object.entries(props || {})) {
    if (value === undefined || value === null || value === false) continue
    if (key.startsWith('on')) element.addEventListener(key.slice(2), value)
    else if (key === 'class') element.className = [element.className, value].filter(Boolean).join(' ')
    else if (key === 'value') element.value = value
    else if (key in element && typeof value !== 'string') element[key] = value
    else element.setAttribute(key, value === true ? '' : value)
  }
  element.append(...children.flat(9).filter((child) => child !== null && child !== undefined && child !== false))
  return element
}

const picture = (path) => '/assets/' + path.split('/').map(encodeURIComponent).join('/')
const clone = (value) => (value === undefined ? null : JSON.parse(JSON.stringify(value)))
const toLines = (text) => text.split('\n').map((line) => line.trim()).filter(Boolean)

/** A key without a value and no key mean the same, as on the server. */
const clean = (value) => {
  if (Array.isArray(value)) return value.map(clean)
  if (value && typeof value === 'object') {
    return Object.fromEntries(Object.keys(value).sort().filter((key) => value[key] !== null).map((key) => [key, clean(value[key])]))
  }
  return value
}

/** Headings without entries and entries without words are nothing: the server drops them too. */
const isEmpty = (value) => {
  if (!value || typeof value === 'string') return !value
  if (!Array.isArray(value)) return !value.text && !value.pros?.length && !value.cons?.length
  return value.every((item) => !item || (typeof item === 'object' && (item.entries ? item.entries.every((entry) => !entry.name && !entry.lines.length) : !item.text)))
}
const same = (a, b) => (isEmpty(a) && isEmpty(b)) || JSON.stringify(clean(a)) === JSON.stringify(clean(b))

function plural(count, one, few, many) {
  const tens = count % 100
  const ones = count % 10
  if (tens > 10 && tens < 20) return many
  return ones === 1 ? one : ones > 1 && ones < 5 ? few : many
}

let toastTimer
function toast(text) {
  $('#toast').textContent = text
  $('#toast').classList.add('on')
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => $('#toast').classList.remove('on'), 3500)
}

class ApiError extends Error {
  constructor(code, message) {
    super(message)
    this.code = code
  }
}

async function api(method, path, body) {
  let response
  try {
    response = await fetch('/api/' + path, { method, headers: { 'X-Editor': '1' }, body: body && JSON.stringify(body) })
  } catch {
    throw new ApiError(0, 'нет связи с панелью')
  }
  const result = await response.json().catch(() => ({}))
  if (!response.ok) throw new ApiError(response.status, result.error || 'ошибка ' + response.status)
  return result
}

const heroPath = (folder, lang) => `hero/${encodeURIComponent(folder)}/${lang}`

// ===== words =====

const TABS = [['guide', 'Гайд'], ['abilities', 'Способности'], ['talents', 'Таланты'], ['about', 'Описание'], ['changes', 'Изменения']]

const FIELDS = {
  guide: ['Стиль игры', 'Как играть за героя: его роль, сильные стороны, что делать в начале и в драках. Ctrl+B делает выделенное жирным.'],
  items: ['Рекомендуемые предметы', 'Что покупать по ходу игры. Под предметом напишите, чем он полезен этому герою.'],
  counters: ['Противостояние', 'Против кого герой хорош, против кого плох и с кем играет вместе.'],
  tips: ['Советы', 'Приёмы и хитрости, сгруппированные по темам или способностям.'],
  short: ['Коротко о герое', 'Одна фраза в начале страницы героя.'],
  bio: ['История', 'Лор героя.'],
  trivia: ['Интересные факты', 'Каждая строка — отдельный факт.'],
  description: ['Описание', 'Числа относятся к текущему патчу, меняйте их, только если уверены.'],
  notes: ['Примечания из игры', 'Каждая строка — отдельное примечание.'],
  scepter: ["Aghanim's Scepter", 'Что меняет Аганим.'],
  shard: ["Aghanim's Shard", 'Что меняет Шард.'],
  wikiNotes: ['Подробности и механики', 'Тонкости, взаимодействия с другими способностями и предметами.'],
}

const PRESETS = {
  ru: {
    items: [['Начальные предметы', 3], ['Ранняя игра', 3], ['Середина игры', 3], ['Поздняя игра', 3], ['Ситуативные предметы', 3]],
    counters: [['Плох против', 2], ['Хорош против', 2], ['Хорош вместе с', 2]],
    tips: [['Общие советы', 3], ['На линии', 3], ['В командных драках', 3]],
    parts: ['Другое', 'Предметы'],
  },
  en: {
    items: [['Starting items', 3], ['Early game', 3], ['Mid game', 3], ['Late game', 3], ['Situational items', 3]],
    counters: [['Bad against', 2], ['Good against', 2], ['Works well with', 2]],
    tips: [['General', 3], ['Laning', 3], ['Teamfights', 3]],
    parts: ['Others', 'Items'],
  },
}

const STATUS = { draft: ['Черновик', 'info'], sent: ['Ждёт проверки', 'warn'], returned: ['Вернули', 'warn'] }
const FILTERS = [['all', 'Все'], ['noguide', 'Нет гайда'], ['mine', 'В работе'], ['sent', 'Ждут проверки'], ['stale', 'Перепроверить'], ['done', 'Проверенные']]

// ===== state =====

const S = {
  me: null,
  heroes: [],
  catalog: null,
  lang: localStorage.lang === 'en' ? 'en' : 'ru',
  filter: 'all',
  query: '',
  hero: null,
  tab: 'guide',
  /** path → {value, stale, confirmed}: what people wrote or marked as right. */
  fields: {},
  /** The same hero in the other language, loaded when asked for. */
  other: null,
  references: new Set(),
  showPreview: false,
}

const heroInfo = () => S.heroes.find((hero) => hero.folder === S.hero.folder)
const editable = (path) => S.hero.editable.find((field) => field.path === path)
const valueOf = (path) => (path in S.fields ? S.fields[path].value : editable(path)?.source)

/** What the app shows now. */
const acceptedOf = (path) => {
  const accepted = S.hero.accepted?.fields[path]
  return accepted && !accepted.stale ? accepted.value : editable(path)?.source
}

/** Fields that will change in the app when the draft is accepted. */
const changedPaths = () => S.hero.editable.map((field) => field.path)
  .filter((path) => !S.fields[path]?.stale && !same(valueOf(path), acceptedOf(path)))
const confirmedPaths = () => S.hero.editable.map((field) => field.path)
  .filter((path) => S.fields[path] && !S.fields[path].stale && !isEmpty(valueOf(path)) && same(valueOf(path), acceptedOf(path)))

const abilityOf = (key) => S.hero.source.abilities.find((ability) => ability.key === key)

function fieldName(path) {
  const [kind, key, part] = path.split('/')
  if (kind === 'ability') return `${abilityOf(key)?.name || key} — ${FIELDS[part][0]}`
  if (kind === 'talent') return `Талант ${key} уровня, ${part === 'left' ? 'слева' : 'справа'}`
  return FIELDS[kind][0]
}

const tabOf = (path) => {
  const kind = path.split('/')[0]
  if (kind === 'ability') return 'abilities'
  if (kind === 'talent') return 'talents'
  return ['short', 'bio', 'trivia'].includes(kind) ? 'about' : 'guide'
}

// ===== dialogs =====

function dialog(title, content, actions, canClose = true) {
  const element = $('#dialog')
  element.replaceChildren(h('h2', {}, title), ...content, h('div.actions', {}, canClose && h('button.ghost', { onclick: closeDialog }, 'Закрыть'), ...(actions || [])))
  element.oncancel = (event) => { if (!canClose) event.preventDefault() }
  if (!element.open) element.showModal()
}

const closeDialog = () => $('#dialog').close()

function confirmDialog(title, text, action, onConfirm) {
  dialog(title, [h('p', {}, text)], [h('button.primary', { onclick: () => { closeDialog(); onConfirm() } }, action)])
}

/** Pick a hero or an item by its icon. */
async function pick(kinds, onPick) {
  S.catalog ||= await api('GET', 'catalog')
  let kind = kinds[0]
  const grid = h('div.picker')
  const search = h('input', { type: 'search', placeholder: 'Название на английском…', 'aria-label': 'Поиск' })
  const tabs = h('div.switch')
  const fill = () => {
    const query = search.value.trim().toLowerCase()
    tabs.replaceChildren(...kinds.map((item) => h('button', { 'aria-pressed': String(item === kind), onclick: () => { kind = item; fill() } }, item === 'heroes' ? 'Герои' : 'Предметы')))
    const found = S.catalog[kind].filter((entry) => entry.name.toLowerCase().includes(query))
    grid.replaceChildren(...found.map((entry) => h('button', { onclick: () => { closeDialog(); onPick(entry) } }, h('img', { src: picture(entry.icon), alt: '', loading: 'lazy' }), entry.name)))
    if (!found.length) grid.append(h('p.nothing', {}, 'Ничего не нашлось'))
  }
  fill()
  search.addEventListener('input', fill)
  search.addEventListener('keydown', (event) => {
    if (event.key !== 'Enter') return
    // without it the same Enter starts a new line in the text that gets the focus
    event.preventDefault()
    grid.querySelector('button')?.click()
  })
  dialog(kinds.length > 1 ? 'Герой или предмет' : 'Предмет', [kinds.length > 1 && tabs, h('p.hint', {}, 'Enter выберет первый из найденных'), search, grid].filter(Boolean))
  search.focus()
}
