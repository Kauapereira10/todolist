
const API = '/api';

const LABELS = {
    status: { TO_DO: 'A fazer', IN_PROGRESS: 'Em andamento', COMPLETED: 'Concluída', CANCELLED: 'Cancelada' },
    priority: { NONE: 'Sem prioridade', LOW: 'Baixa', MEDIUM: 'Média', HIGH: 'Alta' },
};

let tasks = [];
let categories = [];
let editingId = null; // null = criando; número = editando

const $ = (sel) => document.querySelector(sel);

// Cria elementos sem usar innerHTML (evita injeção de HTML vindo do usuário).
function h(tag, props = {}, ...children) {
    const el = document.createElement(tag);
    for (const [key, value] of Object.entries(props)) {
        if (key === 'class') el.className = value;
        else if (key.startsWith('on')) el.addEventListener(key.slice(2), value);
        else if (value !== false && value != null) el.setAttribute(key, value === true ? '' : value);
    }
    el.append(...children.flat().filter((c) => c != null));
    return el;
}

// ---------- API ----------

async function api(path, { method = 'GET', body } = {}) {
    const res = await fetch(API + path, {
        method,
        headers: body !== undefined ? { 'Content-Type': 'application/json' } : {},
        body: body !== undefined ? JSON.stringify(body) : undefined,
    });
    if (res.status === 204) return null;
    const data = await res.json().catch(() => null);
    if (!res.ok) {
        const details = (data?.errors || []).map((e) => `${e.field}: ${e.mensage ?? e.message}`);
        const error = new Error([data?.message || 'Algo deu errado.', ...details].join(' | '));
        error.status = res.status;
        throw error;
    }
    return data;
}

// ---------- Utilidades ----------

let toastTimer;
function toast(message) {
    const el = $('#toast');
    el.textContent = message;
    el.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.remove('show'), 5000);
}

function todayISO() {
    const d = new Date();
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

function formatDate(iso) {
    const [y, m, d] = iso.split('-').map(Number);
    return new Date(y, m - 1, d).toLocaleDateString('pt-BR', { day: '2-digit', month: 'short' });
}

const isClosed = (t) => t.status === 'COMPLETED' || t.status === 'CANCELLED';

// ---------- Carregamento ----------

async function loadCategories() {
    try {
        categories = await api('/categories');
        fillFilterCategories();
    } catch (e) {
        toast(e.message);
    }
}

async function loadTasks() {
    const params = new URLSearchParams();
    for (const key of ['status', 'priority', 'categoryId']) {
        const value = $('#f-' + key).value;
        if (value) params.set(key, value);
    }
    const qs = params.toString();
    try {
        tasks = await api('/tasks' + (qs ? '?' + qs : ''));
        render();
    } catch (e) {
        toast(e.message);
    }
}

function fillFilterCategories() {
    const select = $('#f-categoryId');
    const current = select.value;
    select.replaceChildren(
        h('option', { value: '' }, 'Todas'),
        ...categories.map((c) => h('option', { value: c.id }, c.name)),
    );
    select.value = categories.some((c) => String(c.id) === current) ? current : '';
}

// ---------- Renderização ----------

function render() {
    // Abertas primeiro, depois por prazo mais próximo.
    const sorted = [...tasks].sort(
        (a, b) => isClosed(a) - isClosed(b) || a.dueDate.localeCompare(b.dueDate),
    );
    $('#list').replaceChildren(...sorted.map(card));

    const done = tasks.filter((t) => t.status === 'COMPLETED').length;
    $('#summary').textContent = tasks.length ? `${done} de ${tasks.length} concluídas` : '';

    const filtered = ['status', 'priority', 'categoryId'].some((k) => $('#f-' + k).value);
    const empty = $('#empty');
    empty.hidden = tasks.length > 0;
    empty.textContent = filtered
        ? 'Nenhuma tarefa com esses filtros.'
        : 'Você ainda não tem tarefas. Clique em "Nova tarefa" para começar.';
}

function card(t) {
    const closed = isClosed(t);
    const overdue = !closed && t.dueDate < todayISO();
    const done = t.status === 'COMPLETED';

    return h('li', { class: 'card' + (closed ? ' closed' : ''), 'data-priority': t.priority },
        h('button', {
            class: 'check', type: 'button',
            'aria-pressed': String(done),
            'aria-label': done ? 'Reabrir tarefa' : 'Concluir tarefa',
            onclick: () => changeStatus(t.id, done ? 'TO_DO' : 'COMPLETED'),
        }),
        h('div', {},
            h('div', { class: 'title' }, t.title),
            t.description ? h('p', { class: 'desc' }, t.description) : null,
            h('div', { class: 'meta' },
                h('span', { class: 'chip' }, 'Prioridade: ' + LABELS.priority[t.priority]),
                t.category ? h('span', { class: 'chip' }, t.category.name) : null,
                h('span', { class: 'chip' + (overdue ? ' overdue' : '') },
                    (overdue ? 'Atrasada · ' : 'Prazo ') + formatDate(t.dueDate)),
            ),
        ),
        h('div', { class: 'side' },
            h('select', {
                'aria-label': 'Status da tarefa',
                onchange: (e) => changeStatus(t.id, e.target.value),
            }, Object.entries(LABELS.status).map(([value, label]) =>
                h('option', { value, selected: value === t.status }, label))),
            h('div', {},
                h('button', { class: 'ghost small-btn', type: 'button', onclick: () => openTaskDialog(t) }, 'Editar'),
                h('button', { class: 'danger small-btn', type: 'button', onclick: () => removeTask(t) }, 'Excluir'),
            ),
        ),
    );
}

// ---------- Ações em tarefas ----------

async function changeStatus(id, status) {
    try {
        await api(`/tasks/${id}/status`, { method: 'PATCH', body: { status } });
    } catch (e) {
        toast(e.message); // ex.: 409 de transição inválida
    }
    loadTasks(); // recarrega sempre, para a tela refletir o que o servidor decidiu
}

async function removeTask(t) {
    if (!confirm(`Excluir a tarefa "${t.title}"?`)) return;
    try {
        await api(`/tasks/${t.id}`, { method: 'DELETE' });
    } catch (e) {
        toast(e.message);
    }
    loadTasks();
}

// ---------- Dialog de tarefa ----------

function openTaskDialog(task = null) {
    editingId = task ? task.id : null;
    $('#task-dialog-title').textContent = task ? 'Editar tarefa' : 'Nova tarefa';
    $('#t-title').value = task?.title ?? '';
    $('#t-desc').value = task?.description ?? '';
    $('#t-priority').value = task?.priority ?? 'NONE';
    $('#t-due').value = task?.dueDate ?? '';
    if (!task) $('#t-due').min = todayISO();
    else $('#t-due').removeAttribute('min');

    $('#t-category').replaceChildren(
        h('option', { value: '' }, task ? 'Sem categoria' : 'Deixar a IA escolher'),
        ...categories.map((c) => h('option', { value: c.id }, c.name)),
    );
    $('#t-category').value = task?.category ? String(task.category.id) : '';
    $('#t-hint').textContent = task ? '' : 'Sem categoria escolhida, a IA sugere uma. Isso pode levar alguns segundos.';
    $('#task-dialog').showModal();
}

$('#task-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    const categoryValue = $('#t-category').value;
    const body = {
        title: $('#t-title').value.trim(),
        description: $('#t-desc').value.trim() || null,
        priority: $('#t-priority').value,
        dueDate: $('#t-due').value,
        categoryId: categoryValue ? Number(categoryValue) : null,
    };

    const button = $('#t-save');
    button.disabled = true;
    button.textContent = 'Salvando…';
    try {
        if (editingId === null) await api('/tasks', { method: 'POST', body });
        else await api(`/tasks/${editingId}`, { method: 'PUT', body });
        $('#task-dialog').close();
        await Promise.all([loadCategories(), loadTasks()]); // a IA pode ter criado categoria nova
    } catch (e) {
        toast(e.message);
    } finally {
        button.disabled = false;
        button.textContent = 'Salvar tarefa';
    }
});

// ---------- Dialog de categorias ----------

function renderCategoryList() {
    const list = $('#cat-list');
    if (!categories.length) {
        list.replaceChildren(h('li', { class: 'muted' }, 'Nenhuma categoria ainda.'));
        return;
    }
    list.replaceChildren(...categories.map((c) => {
        const input = h('input', { value: c.name, maxlength: 50, 'aria-label': 'Nome da categoria' });
        return h('li', {},
            input,
            h('button', { class: 'ghost small-btn', type: 'button', onclick: () => renameCategory(c, input.value) }, 'Salvar'),
            h('button', { class: 'danger small-btn', type: 'button', onclick: () => removeCategory(c) }, 'Excluir'),
        );
    }));
}

async function renameCategory(category, name) {
    if (name.trim() === category.name) return;
    try {
        await api(`/categories/${category.id}`, { method: 'PUT', body: { name: name.trim() } });
        await Promise.all([loadCategories(), loadTasks()]);
        renderCategoryList();
        toast('Categoria renomeada.');
    } catch (e) {
        toast(e.message);
    }
}

async function removeCategory(category) {
    if (!confirm(`Excluir a categoria "${category.name}"?`)) return;
    try {
        await api(`/categories/${category.id}`, { method: 'DELETE' });
        await loadCategories();
        renderCategoryList();
    } catch (e) {
        toast(e.message); // 409 se ainda houver tarefas nela
    }
}

$('#cat-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    try {
        await api('/categories', { method: 'POST', body: { name: $('#c-name').value.trim() } });
        $('#c-name').value = '';
        await loadCategories();
        renderCategoryList();
    } catch (e) {
        toast(e.message);
    }
});

// ---------- Eventos gerais ----------

$('#btn-new').addEventListener('click', () => openTaskDialog());
$('#btn-cats').addEventListener('click', () => {
    renderCategoryList();
    $('#cat-dialog').showModal();
});
document.querySelectorAll('[data-close]').forEach((btn) =>
    btn.addEventListener('click', () => btn.closest('dialog').close()));
['status', 'priority', 'categoryId'].forEach((k) => $('#f-' + k).addEventListener('change', loadTasks));

// Início: categorias primeiro (preenchem o filtro), depois tarefas.
loadCategories().then(loadTasks);