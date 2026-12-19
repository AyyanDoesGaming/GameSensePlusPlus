function readOrder(text) {
  const lines = text.toLowerCase().replace(/[’]/g, "'").split(/\n+/)
    .map(s => s.trim().replace(/\s+/g, " ")).filter(Boolean);
  const rules = [
    ["canceled", /^(?:(?:your )?order (?:has been |was )?)?cancell?ed$/],
    ["delivered", /^(?:(?:your )?(?:food|order) (?:has been |was |is )?)?delivered(?: at .+)?$|^enjoy your (?:food|meal)$/],
    ["arrived", /(?:driver|order|food) (?:is here|has arrived)|^arrived$/],
    ["near", /almost (?:there|here)|arriving (?:soon|now)|driver is nearby/],
    ["driving", /on (?:its |the |their |your )?way|out for delivery|headed your way/],
    ["pickedup", /(?:driver|courier) (?:has )?picked up|^order picked up$/],
    ["ready", /ready for (?:pick ?up|collection)$/],
    ["delayed", /running (?:a little )?late|(?:order|delivery) (?:is )?delayed/],
    ["preparing", /preparing (?:your |the )?(?:order|food)|being prepared|^preparing$|in the works|in the kitchen|making your (?:food|order)|^getting ready$/],
    ["confirmed", /(?:order (?:was |is |has been )?(?:confirmed|placed|received)|confirmed your order|^confirmed$)/]
  ];
  let stage = "";
  const matches = [];
  for (const line of lines) {
    const label = line.replace(/[.!]+$/, "");
    if (label.length > 95 || /\b(?:if|when|once|will|until|after|before|not)\b|\?/.test(label)) continue;
    const match = rules.find(([, re]) => re.test(label));
    if (match) matches.push(match[0]);
  }
  // A list of all tracker steps is not evidence of the current step.
  if (new Set(matches).size === 1) stage = matches[0];
  let eta = "";
  for (let i = 0; i < lines.length; i++) {
    if (!/\b(?:eta|arriv(?:al|ing|es)|deliver(?:y|ing)|estimated|expected|ready by|between)\b/.test(lines[i])) continue;
    const snippet = lines.slice(i, i + 2).join(" ").replace(/[–—]/g, "-").replace(/\s*(?:-|\bto\b)\s*/g, "-");
    const time = snippet.match(/\b(?:0?[1-9]|1[012]):[0-5]\d(?:\s?[ap]m)?(?:-(?:0?[1-9]|1[012]):[0-5]\d(?:\s?[ap]m)?)?\b/);
    const minutes = snippet.match(/\b(\d{1,3}(?:-\d{1,3})?)\s*min(?:ute)?s?\b/);
    if (time) eta = time[0].toUpperCase().replace(/\b0(?=\d:)/g, "");
    else if (minutes) eta = minutes[1] + " min";
    if (eta) break;
  }
  return stage || eta ? (stage || "eta") + "|" + eta : "";
}

if (typeof module !== "undefined") module.exports = readOrder;
else if (globalThis.stopOrder) globalThis.stopOrder();
else {
  const startUrl = location.origin + location.pathname;
  let prior, sentAt = 0, timer;
  const notify = value => chrome.runtime.sendMessage(value).catch(() => clearInterval(timer));
  globalThis.stopOrder = () => {
    clearInterval(timer);
    delete globalThis.stopOrder;
    notify("stop");
  };
  const update = () => {
    if (location.origin + location.pathname !== startUrl) return globalThis.stopOrder();
    const root = document.querySelector("main") || document.body;
    const current = root.querySelector('[aria-current="step"],[role="status"],[aria-live="polite"]');
    const summary = readOrder(root.innerText);
    const selected = current && readOrder(current.innerText);
    const value = selected && !selected.startsWith("eta|")
      ? selected.split("|")[0] + "|" + (summary.split("|")[1] || selected.split("|")[1])
      : summary;
    if (value === prior && Date.now() - sentAt < 20000) return;
    prior = value;
    sentAt = Date.now();
    notify(value);
  };
  timer = setInterval(update, 3000);
  update();
}
