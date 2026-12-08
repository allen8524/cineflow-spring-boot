(() => {
    const form = document.querySelector('#cf-catalog-filter');
    if (!form) return;
    const query = document.querySelector('#cf-movie-search');
    const reset = form.querySelector('button[type=reset]');
    const count = document.querySelector('#cf-movie-count');
    const empty = document.querySelector('#cf-no-results');
    const cards = Array.from(document.querySelectorAll('.cf-catalog .cf-program-card[data-title]'));
    if (!cards.length) return;

    const normalize = value => value.normalize('NFKC').toLocaleLowerCase('ko-KR').trim();
    const show = () => {
        const needle = normalize(query.value);
        const status = form.elements.namedItem('status').value;
        let visible = 0;
        cards.forEach(card => {
            card.hidden = !normalize(card.dataset.title).includes(needle)
                || Boolean(status && status !== card.dataset.status);
            if (!card.hidden) card.querySelector('.cf-program-card__rank').textContent = String(++visible);
        });
        count.textContent = (needle || status ? '검색 결과 ' : '전체 ') + visible + '편';
        empty.hidden = visible !== 0;
        reset.hidden = !needle && !status;
    };

    form.hidden = false;
    form.addEventListener('submit', event => event.preventDefault());
    form.addEventListener('input', show);
    form.addEventListener('change', show);
    form.addEventListener('reset', () => requestAnimationFrame(() => {
        show();
        query.focus();
    }));
    show();
})();
