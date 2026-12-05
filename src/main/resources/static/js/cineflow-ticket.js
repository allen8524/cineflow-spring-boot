(() => {
    const copy = document.querySelector('[data-copy-booking-code]');
    const code = document.getElementById('ct-booking-code');
    const status = document.querySelector('[data-copy-status]');

    if (copy && code && status && navigator.clipboard?.writeText) {
        copy.hidden = false;
        copy.addEventListener('click', async () => {
            try {
                await navigator.clipboard.writeText(code.textContent.trim());
                status.textContent = '예매번호를 복사했어요.';
            } catch {
                status.textContent = '복사하지 못했어요. 예매번호를 직접 선택해 복사해 주세요.';
            }
        });
    }

    document.querySelectorAll('[data-confirm-cancellation]').forEach((form) => {
        form.addEventListener('submit', (event) => {
            if (!window.confirm('이 예매를 취소할까요? 취소하면 선택한 좌석이 해제돼요.')) {
                event.preventDefault();
            }
        });
    });
})();
