// Commands run only for the selected HTTP(S) page. This is page content.
// There is no channel back to the browser, local storage or file access.
(command) => {
  if (command === "read") {
    const prev = document.getElementById("reddy-article-style");
    if (prev) { prev.remove(); return; }
    const article = document.querySelector("article") || document.querySelector("main");
    if (!article || !article.querySelector("p")) return;
    const style = document.createElement("style");
    style.id = "reddy-article-style";
    style.textContent = `
      :is(article,main) {max-width:70ch!important;margin-inline:auto!important;
        padding:2rem!important;background:#faf4e7!important;color:#28221b!important}
      :is(article,main) :is(p,li,blockquote) {font:20px/1.75 Georgia,serif!important;
        color:#28221b!important;letter-spacing:normal!important}
      :is(article,main) :is(h1,h2,h3,h4) {color:#28221b!important}
      :is(article,main) a {color:#754223!important}
      :is(article,main) img {max-width:100%!important;height:auto!important}
    `;
    document.head.append(style);
    article.scrollIntoView({block:"start"});
    return;
  }
  const candidates = Array.from(document.querySelectorAll("video,audio"));
  const media = candidates.find(m => !m.paused && !m.ended) ||
    candidates.find(m => m.currentTime > 0) || candidates[0];
  if (!media) return;
  switch (command) {
    case "play": media.paused ? media.play().catch(() => {}) : media.pause(); break;
    case "back":
    case "ahead":
      if (Number.isFinite(media.duration))
        media.currentTime = Math.min(media.duration, Math.max(0,
          media.currentTime + (command === "back" ? -10 : 10)));
      break;
    case "speed": {
      const values = [1,1.25,1.5,1.75,2];
      media.playbackRate = values[(values.indexOf(media.playbackRate)+1) % values.length];
      break;
    }
    case "pip":
      if (document.pictureInPictureElement) document.exitPictureInPicture().catch(() => {});
      else if (media.requestPictureInPicture && document.pictureInPictureEnabled)
        media.requestPictureInPicture().catch(() => {});
      break;
  }
}
