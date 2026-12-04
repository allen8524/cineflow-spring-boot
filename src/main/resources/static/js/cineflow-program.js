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

    const switcher = document.querySelector('.cf-segment');
    if (!switcher) return;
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
