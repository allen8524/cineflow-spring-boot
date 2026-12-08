(() => {
    const dialog = document.querySelector('.md-dialog');
    if (!dialog || typeof dialog.showModal !== 'function') return;
    const body = dialog.querySelector('.md-dialog-body');
    const title = dialog.querySelector('#md-dialog-heading');
    const prev = dialog.querySelector('[data-media-prev]');
    const next = dialog.querySelector('[data-media-next]');
    const external = dialog.querySelector('[data-media-external]');
    const stills = Array.from(document.querySelectorAll('[data-still]'));
    let opener;
    let index = -1;

    function render(link) {
        title.textContent = link.dataset.title;
        body.replaceChildren();
        const video = Boolean(link.dataset.embed);
        prev.hidden = video || index < 1;
        next.hidden = video || index >= stills.length - 1;
        external.hidden = !video;
        if (video) {
            const player = document.createElement('iframe');
            player.src = link.dataset.embed;
            player.title = link.dataset.title;
            player.allowFullscreen = true;
            player.referrerPolicy = 'strict-origin-when-cross-origin';
            external.href = link.href;
            body.append(player);
        } else {
            const img = document.createElement('img');
            img.src = link.dataset.still;
            img.alt = link.dataset.title;
            body.append(img);
        }
    }
    document.querySelectorAll('[data-embed], [data-still]').forEach(link => link.addEventListener('click', event => {
        if (event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
        event.preventDefault();
        opener = link;
        index = stills.indexOf(link);
        render(link);
        dialog.showModal();
    }));
    function step(change) {
        const target = index + change;
        if (index < 0 || target < 0 || target >= stills.length) return;
        index = target;
        render(stills[index]);
        if (document.activeElement === document.body) dialog.querySelector('form button').focus();
    }
    prev.addEventListener('click', () => step(-1));
    next.addEventListener('click', () => step(1));
    dialog.addEventListener('keydown', event => {
        if (index < 0 || !['ArrowLeft', 'ArrowRight'].includes(event.key)) return;
        event.preventDefault();
        step(event.key === 'ArrowLeft' ? -1 : 1);
    });
    dialog.addEventListener('close', () => {
        body.replaceChildren();
        opener?.focus();
    });
})();
