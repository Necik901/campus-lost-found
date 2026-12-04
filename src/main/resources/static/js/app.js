/* 校园失物招领 · 前端交互 */

const state = {
    token: localStorage.getItem('lf_token') || '',
    user: JSON.parse(localStorage.getItem('lf_user') || 'null'),
    view: 'home',
    filters: { type: '', category: '', keyword: '', page: 1, size: 12 },
    publishType: 'LOST',
    authMode: 'login'
};

/* ---------------- 基础工具 ---------------- */

const $ = (sel) => document.querySelector(sel);
const $$ = (sel) => Array.from(document.querySelectorAll(sel));

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}

function fmtTime(value) {
    if (!value) return '—';
    return String(value).replace('T', ' ').slice(0, 16);
}

function toast(message, isError = false) {
    let el = document.querySelector('.toast');
    if (!el) {
        el = document.createElement('div');
        el.className = 'toast';
        document.body.appendChild(el);
    }
    el.textContent = message;
    el.className = 'toast show' + (isError ? ' error' : '');
    clearTimeout(el._timer);
    el._timer = setTimeout(() => { el.className = 'toast'; }, 2600);
}

async function api(path, options = {}) {
    const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
    if (state.token) headers['X-Token'] = state.token;
    const resp = await fetch(path, { ...options, headers });
    let payload;
    try {
        payload = await resp.json();
    } catch (e) {
        throw new Error('服务响应异常');
    }
    if (payload.code !== 0) {
        // 登录态失效时清空本地凭证，但不主动弹窗打断浏览
        if (payload.code === 1002) clearAuth();
        throw new Error(payload.message || '请求失败');
    }
    return payload.data;
}

/* ---------------- 登录态 ---------------- */

function clearAuth() {
    state.token = '';
    state.user = null;
    localStorage.removeItem('lf_token');
    localStorage.removeItem('lf_user');
    renderUserArea();
}

function saveAuth(token, user) {
    state.token = token;
    state.user = user;
    localStorage.setItem('lf_token', token);
    localStorage.setItem('lf_user', JSON.stringify(user));
    renderUserArea();
}

function renderUserArea() {
    const area = $('#userArea');
    if (state.user) {
        area.innerHTML = `
            <div class="avatar">${escapeHtml(state.user.realName.slice(0, 1))}</div>
            <span class="user-name">${escapeHtml(state.user.realName)}${state.user.role === 'ADMIN' ? ' · 管理员' : ''}</span>
            <button class="btn ghost sm" id="logoutBtn">退出</button>`;
        $('#logoutBtn').onclick = async () => {
            try { await api('/api/auth/logout', { method: 'POST' }); } catch (e) { /* 忽略 */ }
            clearAuth();
            switchView('home');
            toast('已退出登录');
        };
    } else {
        area.innerHTML = '<button class="btn ghost" id="loginBtn">登录</button>';
        $('#loginBtn').onclick = () => openAuth('login');
    }
}

/* ---------------- 视图切换 ---------------- */

function switchView(view) {
    state.view = view;
    $$('.nav-btn').forEach(b => b.classList.toggle('active', b.dataset.view === view));
    const hero = $('.hero');
    if (view === 'home') {
        hero.hidden = false;
        $('.toolbar').hidden = false;
        $('#itemList').hidden = false;
        $('#pager').hidden = false;
        loadItems();
        loadStats();
    } else if (view === 'orders') {
        hero.hidden = true;
        $('.toolbar').hidden = true;
        $('#itemList').hidden = true;
        $('#pager').hidden = true;
        renderOrderPage('mine');
    } else {
        hero.hidden = true;
        $('.toolbar').hidden = true;
        $('#itemList').hidden = true;
        $('#pager').hidden = true;
        renderOrderPage('review');
    }
}

/* ---------------- 统计 ---------------- */

async function loadStats() {
    try {
        const s = await api('/api/stats/overview');
        $('#stats').innerHTML = `
            <div class="stat accent"><b>${s.pendingItems}</b><span>待认领信息</span></div>
            <div class="stat teal"><b>${s.closedItems}</b><span>已成功归还</span></div>
            <div class="stat"><b>${s.totalOrders}</b><span>认领申请</span></div>
            <div class="stat amber"><b>${s.claimSuccessRate}%</b><span>认领完成率</span></div>`;
    } catch (e) { /* 静默 */ }
}

/* ---------------- 列表 ---------------- */

async function loadItems() {
    const { type, category, keyword, page, size } = state.filters;
    const params = new URLSearchParams({ page, size });
    if (type) params.set('type', type);
    if (category) params.set('category', category);
    if (keyword) params.set('keyword', keyword);

    const list = $('#itemList');
    list.innerHTML = '<div class="empty-inline">加载中…</div>';
    try {
        const data = await api('/api/items?' + params.toString());
        if (!data.list.length) {
            list.innerHTML = '';
            $('#emptyState').hidden = false;
            $('#pager').innerHTML = '';
            return;
        }
        $('#emptyState').hidden = true;
        list.innerHTML = data.list.map(cardHtml).join('');
        list.querySelectorAll('.item-card').forEach(card => {
            card.onclick = () => openDetail(card.dataset.id);
        });
        renderPager(data);
    } catch (e) {
        list.innerHTML = `<div class="empty-inline">${escapeHtml(e.message)}</div>`;
    }
}

function cardHtml(item) {
    const isLost = item.type === 'LOST';
    const matched = item.status === 'MATCHED';
    return `
        <article class="item-card" data-id="${item.id}">
            <div class="card-top">
                <span class="tag ${isLost ? 'lost' : 'found'}">${isLost ? '失物' : '招领'}</span>
                <span class="tag status${matched ? ' matched' : ''}">${escapeHtml(item.statusLabel)}</span>
            </div>
            <h4>${escapeHtml(item.title)}</h4>
            <div class="card-meta">
                <span>📍 ${escapeHtml(item.location || '未填写地点')}</span>
                <span>🕒 ${fmtTime(item.eventTime)}</span>
            </div>
            <div class="card-foot">
                <span>${escapeHtml(item.categoryLabel)}</span>
                <span>${escapeHtml(item.publisherName)} · ${item.itemNo}</span>
            </div>
        </article>`;
}

function renderPager(data) {
    const pager = $('#pager');
    if (data.totalPages <= 1) { pager.innerHTML = ''; return; }
    let html = '';
    for (let i = 1; i <= data.totalPages; i++) {
        if (data.totalPages > 7 && Math.abs(i - data.page) > 2 && i !== 1 && i !== data.totalPages) {
            if (i === 2 || i === data.totalPages - 1) html += '<span style="color:#94a3b8">…</span>';
            continue;
        }
        html += `<button class="btn ${i === data.page ? 'primary' : 'ghost'} sm" data-page="${i}">${i}</button>`;
    }
    pager.innerHTML = html;
    pager.querySelectorAll('button').forEach(btn => {
        btn.onclick = () => {
            state.filters.page = Number(btn.dataset.page);
            loadItems();
            window.scrollTo({ top: 320, behavior: 'smooth' });
        };
    });
}

/* ---------------- 详情 ---------------- */

async function openDetail(id) {
    const body = $('#detailBody');
    body.innerHTML = '<div class="empty-inline">加载中…</div>';
    $('#detailTitle').textContent = '信息详情';
    showModal('#detailModal');

    try {
        const [item, matches] = await Promise.all([
            api('/api/items/' + id),
            api(`/api/items/${id}/matches`).catch(() => [])
        ]);
        const isLost = item.type === 'LOST';
        const canApply = item.status === 'PUBLISHED' || item.status === 'MATCHED';
        const isOwner = state.user && state.user.id === item.publisherId;

        body.innerHTML = `
            <div class="detail-head">
                <span class="tag ${isLost ? 'lost' : 'found'}">${isLost ? '失物' : '招领'}</span>
                <span class="tag status">${escapeHtml(item.statusLabel)}</span>
                <span style="margin-left:auto;font-size:12px;color:#94a3b8">${item.itemNo}</span>
            </div>
            <h3 style="font-size:19px;margin-bottom:12px;">${escapeHtml(item.title)}</h3>
            <div class="detail-desc">${escapeHtml(item.description || '发布者未填写详细描述')}</div>
            <div class="kv-grid">
                <div class="kv"><b>分类</b>${escapeHtml(item.categoryLabel)}</div>
                <div class="kv"><b>颜色特征</b>${escapeHtml(item.color || '—')}</div>
                <div class="kv"><b>${isLost ? '丢失' : '拾获'}地点</b>${escapeHtml(item.location || '—')}</div>
                <div class="kv"><b>${isLost ? '丢失' : '拾获'}时间</b>${fmtTime(item.eventTime)}</div>
                <div class="kv"><b>发布人</b>${escapeHtml(item.publisherName)}</div>
                <div class="kv"><b>联系方式</b>${escapeHtml(item.contact || '—')}</div>
            </div>
            ${matches.length ? `
                <div class="section-title">系统匹配到 ${matches.length} 条高度相似的信息</div>
                ${matches.map(m => matchRowHtml(m, id)).join('')}
            ` : `<div class="section-title">暂未匹配到相似信息</div>
                 <p style="font-size:13px;color:#94a3b8;margin-bottom:8px;">新信息发布后系统会自动重新比对。</p>`}
            <div style="display:flex;gap:10px;margin-top:20px;">
                ${!isOwner && canApply ? `<button class="btn primary block" id="applyBtn">${state.user ? '这是我的，申请认领' : '登录后申请认领'}</button>` : ''}
                ${isOwner ? '<p style="font-size:13px;color:#94a3b8;">这是你发布的信息，可在「待我审核」中处理认领申请。</p>' : ''}
            </div>`;

        if ($('#applyBtn')) {
            $('#applyBtn').onclick = () => applyClaim(item.id, null);
        }
        body.querySelectorAll('[data-claim-item]').forEach(btn => {
            btn.onclick = () => applyClaim(btn.dataset.claimItem, btn.dataset.matchId);
        });
    } catch (e) {
        body.innerHTML = `<div class="empty-inline">${escapeHtml(e.message)}</div>`;
    }
}

function matchRowHtml(match, currentItemId) {
    const other = match.lost.id === Number(currentItemId) ? match.found : match.lost;
    const pct = Math.round(match.score * 100);
    return `
        <div class="match-row">
            <div class="score-ring" style="--pct:${pct}%"><span>${pct}</span></div>
            <div class="match-info">
                <h5>${escapeHtml(other.title)}</h5>
                <p>${escapeHtml(match.reason)}</p>
            </div>
            <div class="match-actions">
                <button class="btn ghost sm" data-claim-item="${other.id}" data-match-id="${match.id}">${state.user ? '认领' : '登录'}</button>
            </div>
        </div>`;
}

function applyClaim(itemId, matchId) {
    if (!state.user) { openAuth('login'); return; }
    const proof = prompt('请描述只有失主知道的物品特征，用于发布者核验：');
    if (proof === null) return;
    api('/api/orders', {
        method: 'POST',
        body: JSON.stringify({ itemId: Number(itemId), proof, matchId: matchId ? Number(matchId) : null })
    }).then(() => {
        toast('认领申请已提交，等待发布者审核');
        hideModals();
        switchView('orders');
    }).catch(err => toast(err.message, true));
}

/* ---------------- 订单 ---------------- */

async function renderOrderPage(mode) {
    const container = $('#itemList');
    container.hidden = false;
    container.style.display = 'block';
    container.innerHTML = '<div class="empty-inline">加载中…</div>';

    if (!state.user) {
        container.innerHTML = '<div class="empty-inline">请先登录后查看</div>';
        return;
    }
    try {
        const orders = await api(mode === 'mine' ? '/api/orders/mine' : '/api/orders/received');
        if (mode === 'review') {
            const pending = orders.filter(o => o.status === 'PENDING').length;
            const badge = $('#reviewBadge');
            badge.hidden = pending === 0;
            badge.textContent = pending;
        }
        if (!orders.length) {
            container.innerHTML = `<div class="empty-inline">${mode === 'mine' ? '你还没有发起过认领申请' : '还没有人申请认领你发布的信息'}</div>`;
            return;
        }
        container.innerHTML = orders.map(o => orderHtml(o, mode)).join('');
        bindOrderActions(container, mode);
    } catch (e) {
        container.innerHTML = `<div class="empty-inline">${escapeHtml(e.message)}</div>`;
    }
}

function orderHtml(order, mode) {
    const actions = [];
    if (mode === 'review' && order.status === 'PENDING') {
        actions.push(`<button class="btn primary sm" data-action="approve" data-id="${order.id}">通过</button>`);
        actions.push(`<button class="btn danger sm" data-action="reject" data-id="${order.id}">驳回</button>`);
    }
    if (mode === 'review' && order.status === 'APPROVED') {
        actions.push(`<button class="btn primary sm" data-action="complete" data-id="${order.id}">确认已归还</button>`);
    }
    if (order.status === 'PENDING' && mode === 'mine') {
        actions.push(`<button class="btn ghost sm" data-action="cancel" data-id="${order.id}">取消申请</button>`);
    }
    return `
        <div class="order-card">
            <div class="order-top">
                <span class="order-no">${escapeHtml(order.orderNo)}</span>
                <span class="status-chip ${order.status}">${escapeHtml(order.statusLabel)}</span>
            </div>
            <div class="order-title">${escapeHtml(order.itemTitle)}</div>
            <div style="font-size:12.5px;color:#94a3b8;">
                申请人：${escapeHtml(order.applicantName)} · 提交于 ${fmtTime(order.createdAt)}
            </div>
            <div class="order-proof">认领凭证：${escapeHtml(order.proof)}</div>
            ${order.auditRemark ? `<div style="font-size:12.5px;color:#64748b;">审核备注：${escapeHtml(order.auditRemark)}</div>` : ''}
            ${actions.length ? `<div class="order-actions">${actions.join('')}</div>` : ''}
        </div>`;
}

function bindOrderActions(container, mode) {
    container.querySelectorAll('[data-action]').forEach(btn => {
        btn.onclick = async () => {
            const id = btn.dataset.id;
            const action = btn.dataset.action;
            try {
                if (action === 'approve' || action === 'reject') {
                    const remark = action === 'reject' ? (prompt('驳回理由：') || '信息不符') : '核验通过';
                    await api(`/api/orders/${id}/audit`, {
                        method: 'PUT',
                        body: JSON.stringify({ approve: action === 'approve', remark })
                    });
                    toast(action === 'approve' ? '已通过，其他申请自动失效' : '已驳回');
                } else if (action === 'complete') {
                    await api(`/api/orders/${id}/complete`, { method: 'PUT' });
                    toast('已确认归还，流程闭环');
                } else {
                    await api(`/api/orders/${id}/cancel`, { method: 'PUT' });
                    toast('申请已取消');
                }
                renderOrderPage(mode);
                loadStats();
            } catch (e) {
                toast(e.message, true);
            }
        };
    });
}

/* ---------------- 弹窗控制 ---------------- */

function showModal(sel) { $(sel).hidden = false; }
function hideModals() { $$('.modal').forEach(m => m.hidden = true); }

document.addEventListener('click', (e) => {
    if (e.target.matches('[data-close]')) hideModals();
    if (e.target.classList.contains('modal')) hideModals();
});

function openAuth(mode) {
    state.authMode = mode;
    $('#authTitle').textContent = mode === 'login' ? '登录' : '注册';
    $('#authSubmit').textContent = mode === 'login' ? '登录' : '注册并登录';
    $('#authSwitchText').textContent = mode === 'login' ? '还没有账号？' : '已有账号？';
    $('#authSwitch').textContent = mode === 'login' ? '去注册' : '去登录';
    $$('.register-only').forEach(el => el.hidden = mode === 'login');
    $('#authHint').textContent = '';
    showModal('#authModal');
    setTimeout(() => $('#authUsername').focus(), 60);
}

/* ---------------- 事件绑定 ---------------- */

$('#authSwitch').onclick = () => openAuth(state.authMode === 'login' ? 'register' : 'login');

$('#authSubmit').onclick = async () => {
    const username = $('#authUsername').value.trim();
    const password = $('#authPassword').value;
    const hint = $('#authHint');
    if (!username || !password) { hint.textContent = '请填写用户名和密码'; return; }

    try {
        if (state.authMode === 'register') {
            await api('/api/auth/register', {
                method: 'POST',
                body: JSON.stringify({
                    username, password,
                    realName: $('#authRealName').value.trim() || username,
                    studentNo: $('#authStudentNo').value.trim()
                })
            });
        }
        const data = await api('/api/auth/login', {
            method: 'POST', body: JSON.stringify({ username, password })
        });
        saveAuth(data.token, data.user);
        hideModals();
        toast(`欢迎回来，${data.user.realName}`);
        switchView('home');
    } catch (e) {
        hint.textContent = e.message;
        hint.className = 'hint error';
    }
};

$$('.nav-btn').forEach(btn => {
    btn.onclick = () => switchView(btn.dataset.view);
});

$('#publishBtn').onclick = () => {
    if (!state.user) { openAuth('login'); return; }
    $('#publishHint').textContent = '';
    showModal('#publishModal');
};

$$('#publishType button').forEach(btn => {
    btn.onclick = () => {
        state.publishType = btn.dataset.type;
        $$('#publishType button').forEach(b => b.classList.toggle('active', b === btn));
    };
});

$('#publishSubmit').onclick = async () => {
    const title = $('#pTitle').value.trim();
    if (!title) { $('#publishHint').textContent = '请填写标题'; return; }
    const payload = {
        type: state.publishType,
        title,
        description: $('#pDescription').value.trim(),
        category: $('#pCategory').value,
        color: $('#pColor').value.trim(),
        location: $('#pLocation').value.trim(),
        eventTime: $('#pTime').value ? $('#pTime').value.replace('T', ' ') : null,
        contact: $('#pContact').value.trim()
    };
    try {
        const result = await api('/api/items', { method: 'POST', body: JSON.stringify(payload) });
        hideModals();
        toast(result.tip);
        loadStats();
        loadItems();
        if (result.matches && result.matches.length) {
            setTimeout(() => openDetail(result.item.id), 400);
        }
        $('#pTitle').value = '';
        $('#pDescription').value = '';
    } catch (e) {
        $('#publishHint').textContent = e.message;
    }
};

$$('#typeTabs .tab').forEach(tab => {
    tab.onclick = () => {
        $$('#typeTabs .tab').forEach(t => t.classList.toggle('active', t === tab));
        state.filters.type = tab.dataset.type;
        state.filters.page = 1;
        loadItems();
    };
});

$('#searchBtn').onclick = () => {
    state.filters.keyword = $('#keywordInput').value.trim();
    state.filters.category = $('#categoryFilter').value;
    state.filters.page = 1;
    loadItems();
};

$('#keywordInput').addEventListener('keydown', (e) => {
    if (e.key === 'Enter') $('#searchBtn').click();
});

/* 初始加载 */
renderUserArea();
if (state.user) {
    api('/api/auth/me').catch(() => clearAuth());
}
loadStats();
loadItems();

/* 深链：?item=12 直接打开详情（便于分享），?login=1 打开登录框 */
const deepLink = new URLSearchParams(location.search);
if (deepLink.get('item')) {
    setTimeout(() => openDetail(deepLink.get('item')), 350);
} else if (deepLink.get('login')) {
    openAuth('login');
}
