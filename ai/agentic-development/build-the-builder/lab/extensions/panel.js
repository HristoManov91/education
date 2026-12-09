// Trusted fixed panel; the host supplies credentials only on approved requests.
"use strict";
const session = location.pathname.split("/").at(-1);
const endpoint = "/sessions/" + session + "/ui/messages";
const statusNode = document.getElementById("status");
document.getElementById("send").addEventListener("click", async () => {
    const text = document.getElementById("note").value;
    try {
        const response = await fetch(endpoint, {method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify({id: crypto.randomUUID(), type: "note", text})});
        statusNode.textContent = response.ok ? "sent" : "denied";
    } catch (_) {
        statusNode.textContent = "unavailable";
    }
});
document.getElementById("refresh").addEventListener("click", async () => {
    try {
        const response = await fetch(endpoint);
        if (!response.ok) {
            statusNode.textContent = "denied";
            return;
        }
        const data = await response.json();
        document.getElementById("inbox").textContent = data.messages.map(e => e.text).join("\n");
        statusNode.textContent = "refreshed";
    } catch (_) {
        statusNode.textContent = "unavailable";
    }
});
