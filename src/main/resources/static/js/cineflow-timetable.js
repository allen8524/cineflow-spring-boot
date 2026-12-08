(() => {
    const calendar = document.querySelector('.tt-calendar');
    if (!calendar) return;

    const days = calendar.querySelector('ul');
    const previous = calendar.querySelector('[data-calendar-step="-1"]');
    const next = calendar.querySelector('[data-calendar-step="1"]');
    const current = days.querySelector('[aria-current="date"]');

    function update() {
        const maximum = days.scrollWidth - days.clientWidth;
        previous.setAttribute('aria-disabled', String(days.scrollLeft <= 1));
        next.setAttribute('aria-disabled', String(days.scrollLeft >= maximum - 1));
    }

    function adjust() {
        const available = days.clientWidth + previous.offsetWidth + next.offsetWidth;
        const overflow = days.scrollWidth > available + 1;
        previous.hidden = next.hidden = !overflow;
        if (current && overflow) {
            const view = days.getBoundingClientRect();
            const item = current.getBoundingClientRect();
            if (item.left < view.left || item.right > view.right) {
                days.scrollLeft += item.left - view.left - (view.width - item.width) / 2;
            }
        }
        update();
    }

    calendar.classList.add('is-enhanced');
    calendar.querySelectorAll('[data-calendar-step]').forEach(button => {
        button.addEventListener('click', () => {
            if (button.getAttribute('aria-disabled') === 'true') return;
            const step = days.firstElementChild.offsetWidth;
            const distance = step * Math.max(1, Math.floor(days.clientWidth / step) - 1);
            days.scrollBy({
                left: Number(button.dataset.calendarStep) * distance,
                behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth'
            });
        });
    });
    days.addEventListener('scroll', update, { passive: true });
    new ResizeObserver(adjust).observe(calendar);
    adjust();
})();
