const isGrubhub = url => /^https:\/\/(?:www\.)?grubhub\.com\//i.test(url || "");

function badge(tabId, text, title) {
  chrome.action.setBadgeText({ tabId, text });
  chrome.action.setBadgeBackgroundColor({ tabId, color: text === "ON" ? "#157453" : "#b94719" });
  chrome.action.setTitle({ tabId, title });
}

chrome.action.onClicked.addListener(async tab => {
  if (!isGrubhub(tab.url)) return badge(tab.id, "?", "Open your Grubhub tracking page first");
  try {
    await chrome.scripting.executeScript({target: {tabId: tab.id}, files: ["tracker.js"]});
  } catch {
    badge(tab.id, "!", "Refresh the tracking page and try again");
  }
});

chrome.runtime.onMessage.addListener((body, sender, done) => {
  if (!isGrubhub(sender.url) || sender.frameId !== 0 || !sender.tab ||
      typeof body !== "string" || body.length > 48) return;
  const id = sender.tab.id;
  if (!body) {
    badge(id, "?", "Watching, waiting for a recognizable order status or ETA");
    done();
    return;
  }
  fetch("http://127.0.0.1:47831/order", {
    method: "POST", headers: {"X-GameSense": "order"}, body, credentials: "omit",
    redirect: "error", signal: AbortSignal.timeout(4000)
  }).then(response => {
    if (!response.ok) throw new Error();
    if (body === "stop") badge(id, "", "Click to start tracking");
    else badge(id, "ON", "Sent to GameSense: " + body.replace("|", " ") + ". Click to stop.");
  }).catch(() => badge(id, "!", "Enable Grubhub in GameSense Plus. Retrying automatically."))
    .finally(() => done());
  return true;
});
