(() => {
    const rail = document.querySelector('.cf-feature-rail');
    const actions = document.querySelector('.cf-rail-actions');
    if (rail && actions) {
        const buttons = [...actions.querySelectorAll('button')];
        const update = () => {
            const trailing = rail.scrollWidth - rail.clientWidth - rail.scrollLeft;
            actions.hidden = rail.scrollWidth <= rail.clientWidth + 2;
            buttons[0].disabled = rail.scrollLeft <= 2;
            buttons[1].disabled = trailing <= 2;
        };
        buttons.forEach(button => button.addEventListener('click', () => {
            const gap = Number.parseFloat(getComputedStyle(rail).columnGap) || 0;
            const step = (rail.firstElementChild?.clientWidth || rail.clientWidth) + gap;
            const smooth = !matchMedia('(prefers-reduced-motion: reduce)').matches;
            rail.scrollBy({left: step * Number(button.dataset.railDirection), behavior: smooth ? 'smooth' : 'instant'});
        }));
        rail.addEventListener('scroll', update, {passive: true});
        new ResizeObserver(update).observe(rail);
        update();
    }
})();

(() => {
    const upcomingTracks = document.querySelectorAll('#cf-next-track,#cf-all-track');
    if (!upcomingTracks.length) return;

    const kst = new Intl.DateTimeFormat('en', {
        timeZone: 'Asia/Seoul', year: 'numeric', month: 'numeric', day: 'numeric'
    });
    const parts = Object.fromEntries(kst.formatToParts(new Date()).map(({ type, value }) => [type, value]));
    const today = Date.UTC(Number(parts.year), Number(parts.month) - 1, Number(parts.day));

    for (const track of upcomingTracks) {
        let rank = 0;
        for (const card of track.querySelectorAll('.cf-program-card')) {
            if (card.dataset.status === 'upcoming') {
                const label = card.querySelector('.cf-program-card__countdown[data-release-date]');
                const date = Date.parse((label?.dataset.releaseDate ?? '') + 'T00:00:00Z');
                if (!Number.isFinite(date) || date < today) {
                    card.remove();
                    continue;
                }
                const days = Math.round((date - today) / 86400000);
                label.textContent = days === 0 ? 'D-DAY' : 'D-' + days;
                label.hidden = false;
            }
            card.querySelector('.cf-program-card__rank').textContent = String(++rank);
        }
        if (rank === 0 && track.id === 'cf-next-track') {
            const empty = document.createElement('p');
            empty.className = 'cf-empty';
            empty.textContent = '개봉일이 확인된 예정작이 아직 없어요.';
            track.closest('.cf-program-rail').replaceWith(empty);
        }
    }
})();

(() => {
    const all = document.querySelector('#cf-all-track');
    const switcher = document.querySelector('.cf-segment');
    if (!all || !switcher) return;

    if (!all.childElementCount) {
        all.closest('.cf-program-rail').hidden = true;
        document.querySelector('#cf-all > .cf-empty').hidden = false;
    }

    const choices = [...switcher.querySelectorAll('button')];
    if (!choices.every(button => document.getElementById(button.dataset.program))) return;
    const select = active => choices.forEach(button => {
        const selected = button === active;
        button.setAttribute('aria-pressed', String(selected));
        document.getElementById(button.dataset.program).hidden = !selected;
    });
    choices.forEach(button => button.addEventListener('click', () => select(button)));
    select(choices[0]);
    switcher.hidden = false;
})();

(() => {
    for (const rail of document.querySelectorAll('.cf-program-rail')) {
        const track = rail.querySelector('.cf-program-rail__track');
        if (!track) continue;
        const buttons = [...rail.querySelectorAll('[data-program-direction]')];
        const update = () => {
            const end = track.scrollWidth - track.clientWidth;
            const canScroll = track.clientWidth > 0 && end > 2;
            track.tabIndex = canScroll ? 0 : -1;
            for (const button of buttons) {
                const atEdge = Number(button.dataset.programDirection) < 0
                    ? track.scrollLeft <= 2 : track.scrollLeft >= end - 2;
                button.hidden = !canScroll;
                button.tabIndex = canScroll && !atEdge ? 0 : -1;
                button.setAttribute('aria-disabled', String(atEdge));
            }
        };
        const move = direction => {
            const firstCard = track.firstElementChild;
            if (!firstCard) return;
            const gap = parseFloat(getComputedStyle(track).columnGap) || 0;
            const stride = firstCard.getBoundingClientRect().width + gap;
            if (stride <= 0) return;
            const visible = Math.max(1, Math.round((track.clientWidth + gap) / stride));
            const behavior = matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth';
            track.scrollBy({left: direction * stride * visible, behavior});
        };
        for (const button of buttons) {
            button.addEventListener('click', () => {
                if (button.getAttribute('aria-disabled') !== 'true') move(Number(button.dataset.programDirection));
            });
        }
        track.addEventListener('keydown', event => {
            if (event.target !== track || !['ArrowLeft', 'ArrowRight'].includes(event.key)) return;
            event.preventDefault();
            move(event.key === 'ArrowLeft' ? -1 : 1);
        });
        track.addEventListener('scroll', update, {passive:true});
        new ResizeObserver(update).observe(track);
        track.dataset.enhanced = '';
        update();
    }
})();
