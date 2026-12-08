(() => {
    const root = document.querySelector('.sc-shell');
    if (!root) return;

    const panels = [...root.querySelectorAll('[data-panel]')];
    const tabs = [...root.querySelectorAll('[data-tab]')];
    const getAnchor = hash => hash ? document.getElementById(hash.slice(1)) : null;
    function activate() {
        const target = getAnchor(location.hash);
        const selected = target?.closest('[data-panel]') ?? panels[0];
        panels.forEach(panel => { panel.hidden = panel !== selected; });
        tabs.forEach(tab => {
            if (tab.hash === '#' + selected.id) tab.setAttribute('aria-current', 'page');
            else tab.removeAttribute('aria-current');
        });
        if (target?.tagName === 'DETAILS') target.open = true;
    }
    root.addEventListener('click', event => {
        const link = event.target.closest('a[href^="#"]');
        if (!link || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
        const target = getAnchor(link.hash);
        if (!target?.closest('[data-panel]')) return;
        event.preventDefault();
        if (link.hasAttribute('data-reset-draft')) link.closest('form')?.reset();
        if (location.hash !== link.hash) history.pushState(null, '', link.hash);
        activate();
        if (!link.matches('[data-tab]')) {
            const focusTarget = target.matches('details') ? target.querySelector('summary') : target;
            if (!focusTarget.matches('summary')) focusTarget.tabIndex = -1;
            focusTarget.focus({ preventScroll: true });
            target.scrollIntoView({ block: 'start' });
        }
    });
    window.addEventListener('hashchange', activate);
    activate();

    root.querySelectorAll('[data-js]').forEach(element => { element.hidden = false; });
    const normalize = value => value.toLocaleLowerCase('ko-KR').replace(/\s+/g, ' ').trim();
    for (const name of ['faq', 'notices']) {
        const form = root.querySelector('[data-filter="' + name + '"]');
        const query = form.querySelector('input[type="search"]');
        const options = name === 'faq' ? root.querySelectorAll('[data-category]') : root.querySelectorAll('[data-notice-category]');
        const rows = root.querySelectorAll(name === 'faq' ? '[data-faq]' : '[data-notice]');
        const empty = root.querySelector('[data-empty="' + name + '"]');
        const pager = name === 'faq' ? root.querySelector('.sc-pages') : null;
        const pageSize = 10;
        let page = 1;
        let category = 'all';
        let term = '';
        function filter() {
            let count = 0;
            rows.forEach(row => {
                const group = name === 'faq' ? row.dataset.faq : row.dataset.notice;
                const titleOnly = name === 'notices' && form.querySelector('select').value === 'title';
                const title = row.querySelector('[data-notice-title]');
                const content = title
                    ? title.textContent + (titleOnly ? '' : ' ' + row.dataset.noticeBody)
                    : row.textContent;
                const matches = (category === 'all' || category === group) && normalize(content).includes(term);
                if (matches) count++;
                row.hidden = !matches || (pager && Math.ceil(count / pageSize) !== page);
            });
            empty.hidden = count !== 0;
            if (!pager) return;
            const pages = Math.ceil(count / pageSize);
            pager.hidden = pages < 2;
            if (pager.children.length !== pages) {
                pager.replaceChildren();
                for (let i = 1; i <= pages; i++) {
                    const button = document.createElement('button');
                    button.type = 'button';
                    button.textContent = String(i);
                    button.setAttribute('aria-label', 'FAQ ' + i + '페이지');
                    button.addEventListener('click', () => {
                        page = i;
                        filter();
                        root.querySelector('.sc-faq-head').scrollIntoView({ block: 'start' });
                    });
                    pager.append(button);
                }
            }
            [...pager.children].forEach((button, i) => {
                if (i + 1 === page) button.setAttribute('aria-current', 'page');
                else button.removeAttribute('aria-current');
            });
        }
        options.forEach(button => button.addEventListener('click', () => {
            page = 1;
            category = button.dataset.category ?? button.dataset.noticeCategory;
            options.forEach(option => option.setAttribute('aria-pressed', String(option === button)));
            filter();
        }));
        form.addEventListener('submit', event => {
            event.preventDefault();
            page = 1;
            term = normalize(query.value);
            filter();
        });
        query.addEventListener('input', () => {
            if (query.value === '') {
                page = 1;
                term = '';
                filter();
            }
        });
        filter();
    }

    for (const form of root.querySelectorAll('[data-draft]')) {
        const status = form.querySelector('.sc-status');
        const fallback = form.querySelector('.sc-copy-fallback');
        for (const field of form.querySelectorAll('[data-count]')) {
            field.addEventListener('input', () => {
                field.nextElementSibling.textContent = field.value.length.toLocaleString('ko-KR') + ' / ' + field.maxLength.toLocaleString('ko-KR') + '자';
            });
        }
        form.addEventListener('reset', () => {
            status.textContent = '';
            fallback.hidden = true;
            fallback.querySelector('textarea').value = '';
            queueMicrotask(() => form.querySelectorAll('[data-count]').forEach(field => field.dispatchEvent(new Event('input'))));
        });
        form.addEventListener('submit', async event => {
            event.preventDefault();
            const body = [...form.querySelectorAll('[data-field]')]
                .filter(field => field.value.trim() && (field.type !== 'radio' || field.checked))
                .map(field => field.dataset.field + ': ' + field.value.trim());
            const draft = '[' + form.dataset.draft + ']\n' + body.join('\n');
            fallback.hidden = true;
            try {
                await navigator.clipboard.writeText(draft);
                status.textContent = '문의 내용을 복사했어요. CineFlow에는 전송되지 않았어요.';
            } catch {
                const preview = fallback.querySelector('textarea');
                preview.value = draft;
                fallback.hidden = false;
                preview.select();
                status.textContent = '자동 복사가 제한돼 아래 내용을 직접 복사해 주세요.';
            }
        });
    }
})();
