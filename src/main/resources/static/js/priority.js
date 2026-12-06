document.addEventListener('DOMContentLoaded', () => {
    const form = document.getElementById('priority-form');
    const dialog = document.getElementById('priority-dialog');
    const open = document.getElementById('priority-open');
    if (!form || !dialog || !open) return;
    open.addEventListener('click', () => {
        const plan = form.querySelector('input[name="days"]:checked');
        document.getElementById('priority-term').textContent = `Размещение на ${plan.value} дней`;
        document.getElementById('priority-price').textContent = `${Number(plan.dataset.price).toLocaleString('ru-RU')} ₽`;
        dialog.showModal();
    });
    document.getElementById('priority-cancel').addEventListener('click', () => dialog.close());
    form.addEventListener('submit', event => {
        event.preventDefault();
        document.getElementById('priority-pay').disabled = true;
        document.getElementById('priority-cancel').disabled = true;
        document.getElementById('priority-processing').hidden = false;
        dialog.addEventListener('cancel', e => e.preventDefault(), { once: true });
        setTimeout(() => form.submit(), 800);
    });
});
