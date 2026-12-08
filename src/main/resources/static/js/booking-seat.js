document.addEventListener("DOMContentLoaded", () => {
    const form = document.getElementById("seat-selection-form");
    if (!form) return;

    const seats = [...form.querySelectorAll(".ticket-seat-map .seat[data-seat-code]")];
    const counters = [...form.querySelectorAll(".ticket-counter")];
    const inputs = Object.fromEntries(counters.map(({ dataset: { target } }) =>
        [target, document.getElementById(target + "-count-input")]));
    const selectedInputs = document.getElementById("selected-seat-inputs");
    const selectedNames = document.getElementById("selected-seat-names");
    const totalPrice = document.getElementById("selected-total-price");
    const countNote = document.getElementById("people-count-note");
    const feedback = document.getElementById("seat-selection-feedback");
    const reset = document.getElementById("reset-seat-selection");
    const submit = document.getElementById("seat-payment-submit");
    const maximum = Number(form.dataset.maxPeople);
    const formatPrice = new Intl.NumberFormat("ko-KR");
    const initialCodes = [...selectedInputs.querySelectorAll('input[name="seatCodes"]')].map(input => input.value.trim().toUpperCase());
    const chosen = new Set();
    const count = type => Math.max(0, Number(inputs[type].value) || 0);
    const people = () => Object.keys(inputs).reduce((sum, type) => sum + count(type), 0);

    function render() {
        const total = people();
        const ordered = seats.filter(seat => chosen.has(seat));
        const price = ordered.reduce((sum, seat) => sum + (Number(seat.dataset.seatPrice) || 0), 0);

        counters.forEach(counter => {
            const value = count(counter.dataset.target);
            counter.querySelector("[data-count-display]").textContent = String(value);
            counter.querySelector('[data-action="decrease"]').disabled = value === 0;
            counter.querySelector('[data-action="increase"]').disabled = total >= maximum;
        });
        seats.forEach(seat => {
            const selected = chosen.has(seat);
            seat.classList.toggle("selected", selected);
            if (!seat.disabled) seat.setAttribute("aria-pressed", String(selected));
        });
        selectedInputs.replaceChildren(...ordered.map(seat => {
            const input = document.createElement("input");
            input.type = "hidden";
            input.name = "seatCodes";
            input.value = seat.dataset.seatCode;
            return input;
        }));
        totalPrice.textContent = formatPrice.format(price) + "원";
        selectedNames.textContent = ordered.map(seat => seat.dataset.seatCode).join(", ");
        selectedNames.hidden = ordered.length === 0;
        reset.hidden = ordered.length === 0;
        submit.disabled = total < 1 || total > maximum || ordered.length !== total;
        countNote.textContent = total === 0 ? "인원을 선택하세요."
            : "관람 " + total + "명 · 좌석 " + ordered.length + "/" + total + "석 선택";
        feedback.textContent = "";
    }

    counters.forEach(counter => {
        const type = counter.dataset.target;
        counter.querySelectorAll("button").forEach(button => {
            button.addEventListener("click", () => {
                const increase = button.dataset.action === "increase";
                if (increase ? people() >= maximum : count(type) === 0) return;
                inputs[type].value = count(type) + (increase ? 1 : -1);
                while (chosen.size > people()) chosen.delete([...chosen].at(-1));
                render();
            });
        });
    });

    seats.filter(seat => !seat.disabled).forEach(seat => {
        seat.addEventListener("click", () => {
            if (chosen.has(seat)) {
                chosen.delete(seat);
            } else if (chosen.size < people()) {
                chosen.add(seat);
            } else {
                feedback.textContent = people() === 0 ? "관람 인원부터 선택해 주세요."
                    : "관람 인원 수만큼만 좌석을 선택할 수 있어요.";
                return;
            }
            render();
        });
        if (initialCodes.includes(seat.dataset.seatCode) && chosen.size < people() && chosen.size < maximum) chosen.add(seat);
    });

    reset.addEventListener("click", () => {
        chosen.clear();
        render();
        seats.find(seat => !seat.disabled)?.focus();
    });

    form.addEventListener("submit", event => {
        if (people() === chosen.size && people() > 0 && people() <= maximum) return;
        event.preventDefault();
        feedback.textContent = "관람 인원과 선택한 좌석 수를 확인해 주세요.";
        feedback.focus();
    });

    render();
});
