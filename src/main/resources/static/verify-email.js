const token = new URLSearchParams(window.location.hash.slice(1)).get("token")
    ?? new URLSearchParams(window.location.search).get("token");
if (token) window.history.replaceState({}, document.title, window.location.pathname);
const button = document.getElementById("verify");
const message = document.getElementById("message");

if (!token) {
    button.disabled = true;
    message.textContent = "This verification link is missing its token.";
}

button.addEventListener("click", async () => {
    button.disabled = true;
    message.textContent = "Verifying…";

    try {
        const response = await fetch("/api/v1/auth/verify-email", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ token })
        });

        if (response.ok) {
            message.textContent = "Your email is verified. You can return to the app.";
        } else {
            message.textContent = "This verification link is invalid, expired, or already used.";
        }
    } catch {
        message.textContent = "Verification could not be completed. Please try again later.";
        button.disabled = false;
    }
});
