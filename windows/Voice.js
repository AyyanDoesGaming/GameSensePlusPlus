(() => {
  const pictures = new Map();
  let last = "", tick = 0, delivered = new Map();
  function avatar(url) {
    if (!/^https:\/\/(?:cdn\.discordapp\.com|media\.discordapp\.net)\/(?:avatars|guilds|embed\/avatars)\//i.test(url)) return "";
    if (!pictures.has(url)) {
      if (pictures.size >= 48) pictures.delete(pictures.keys().next().value);
      pictures.set(url, "");
      const icon = new Image();
      icon.crossOrigin = "anonymous";
      icon.onload = () => {
        const c = document.createElement("canvas");
        c.width = c.height = 48;
        c.getContext("2d").drawImage(icon,0,0,48,48);
        pictures.set(url,c.toDataURL("image/png").split(",")[1]);
        send();
      };
      icon.src = url;
    }
    return pictures.get(url);
  }
  function send() {
    const rows = [], current = new Map();
    for (const img of document.querySelectorAll('img[class*="avatar" i], li img')) {
      const row = img.closest('li,[class*="voiceState" i],[class*="voice-state" i]') || img.parentElement;
      const label = row.querySelector('[class*="name" i]');
      const name = (label?.textContent || img.alt || row.textContent || "").trim().slice(0,48);
      if (!name) continue;
      const key = img.src.match(/\/(?:avatars|users)\/(\d{12,24})\//)?.[1] || name;
      const talking = /speaking/i.test(img.className + " " + row.className) ||
          !!row.querySelector('[class*="speaking" i]');
      const badges = [row,...row.querySelectorAll('[class],[aria-label],[title],svg title')]
        .map(n=>[n.getAttribute('class'),n.getAttribute('aria-label'),n.getAttribute('title'),n.tagName==='title'?n.textContent:''].join(' ')).join(' ');
      const deaf = /deafen|deafened|headphones?[-_ ]?(?:off|slash)/i.test(badges);
      const muted = /muted|microphone[-_ ]?(?:off|slash)/i.test(badges);
      const pic = avatar(img.src);
      if (pic) current.set(key,pic);
      rows.push({key,name,talking,muted,deaf});
      if (rows.length >= 32) break;
    }
    const data = JSON.stringify(rows);
    // Keep the JVM's last row picture until the member leaves or the image changes.
    const changed = rows.some(row => current.get(row.key) !== delivered.get(row.key));
    if (data !== last || changed) {
      for (const row of rows) {
        if (current.get(row.key) !== delivered.get(row.key)) row.pic = current.get(row.key);
      }
      window.chrome.webview.postMessage(JSON.stringify(rows));
      delivered = current;
      last = data;
      tick = Date.now();
    }
  }
  new MutationObserver(send).observe(document.body,{childList:true,subtree:true,attributes:true,attributeFilter:["class","src","aria-label","title"]});
  // Cheap liveness signal independent of roster rerenders.
  setInterval(() => {
    if (Date.now()-tick >= 3000) {
      window.chrome.webview.postMessage("[null]");
      tick = Date.now();
    }
  },3000);
  send();
})();
