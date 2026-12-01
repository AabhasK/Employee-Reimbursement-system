// Small touches shared by every page. The pages work the same without this file.
const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

// Counts a figure like "₹12,800.00" up from zero, then puts back the exact text
function countUp(element) {
    const text = element.textContent.trim();
    const target = Number(text.replace(/[^0-9.]/g, ''));
    if (!target) {
        return;
    }
    const prefix = text.startsWith('₹') ? '₹' : '';
    const decimals = text.includes('.') ? 2 : 0;
    const duration = 900;
    const start = performance.now();

    function frame(now) {
        const progress = Math.min((now - start) / duration, 1);
        const eased = 1 - Math.pow(1 - progress, 3);
        if (progress < 1) {
            element.textContent = prefix + (target * eased).toLocaleString('en-US', {
                minimumFractionDigits: decimals,
                maximumFractionDigits: decimals
            });
            requestAnimationFrame(frame);
        } else {
            element.textContent = text;
        }
    }
    requestAnimationFrame(frame);
}

// Shows a spinner on the clicked button and blocks a second click while the page loads
function markBusy(event) {
    const button = event.submitter;
    if (!button) {
        return;
    }
    button.classList.add('is-busy');
    // Disabled after the form data is collected, so the button's own value is still sent
    setTimeout(() => {
        button.disabled = true;
    }, 0);
}

// The back button can bring back a page with a busy button, so reset it
function clearBusy() {
    for (const button of document.querySelectorAll('.is-busy')) {
        button.classList.remove('is-busy');
        button.disabled = false;
    }
}

// The sample claim on the login page walks through the whole lifecycle
function playSampleClaim() {
    const track = document.querySelector('.sample-claim .track');
    if (!track) {
        return;
    }
    const steps = [
        ['SUBMITTED', 'Waiting for manager'],
        ['FINANCE', 'With finance'],
        ['APPROVED', 'Approved, not paid'],
        ['REIMBURSED', 'Paid']
    ];
    const label = track.querySelector('.track-label');
    // The page starts on "With finance"
    let step = 1;
    setInterval(() => {
        step = (step + 1) % steps.length;
        track.className = 'track ' + steps[step][0];
        label.textContent = steps[step][1];
    }, 2200);
}

// Shows the picked file's name on the Attach button
function showPickedFile(event) {
    const input = event.target;
    const label = input.closest('.attach');
    if (!label) {
        return;
    }
    const text = label.querySelector('span');
    if (!text.dataset.empty) {
        text.dataset.empty = text.textContent;
    }
    const file = input.files[0];
    text.textContent = file ? file.name : text.dataset.empty;
    label.classList.toggle('has-file', Boolean(file));
}

document.addEventListener('submit', markBusy);
document.addEventListener('change', showPickedFile);
window.addEventListener('pageshow', clearBusy);

if (!reduceMotion) {
    for (const figure of document.querySelectorAll('.summary .money')) {
        countUp(figure);
    }
    playSampleClaim();
}
