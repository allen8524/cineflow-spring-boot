(() => {
    const header = document.querySelector('.cf-header');
    if (!header) return;
    const button = header.querySelector('.cf-menu-button');
    const menu = header.querySelector('.cf-header__navigation');
    if (!button || !menu) return;

    const setOpen = open => {
        button.setAttribute('aria-expanded', String(open));
        menu.classList.toggle('is-open', open);
    };

    header.classList.add('cf-js');
    button.addEventListener('click', () => setOpen(button.getAttribute('aria-expanded') !== 'true'));
    header.addEventListener('keydown', event => {
        if (event.key !== 'Escape' || button.getAttribute('aria-expanded') !== 'true') return;
        setOpen(false);
        if (button.offsetWidth) button.focus();
    });
    document.addEventListener('focusin', event => {
        if (!header.contains(event.target)) setOpen(false);
    });
    document.addEventListener('pointerdown', event => {
        if (!header.contains(event.target)) setOpen(false);
    });

    const desktop = matchMedia('(min-width: 960px)');
    desktop.addEventListener('change', event => {
        if (event.matches) setOpen(false);
    });
})();
