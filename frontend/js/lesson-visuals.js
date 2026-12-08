/**
 * Visual aids for the "Website" lesson in My Subjects.
 *
 * The lesson text is written by the AI service. This module adds two diagrams
 * that are generated from that same lesson - a concept map and a step-by-step
 * flow - and, when the network allows it, a small gallery of topic images from
 * Wikimedia Commons / Wikipedia. The diagrams always render because they only
 * use the section headings that are already on screen, so the lesson still has
 * images when the external image search is unavailable.
 *
 * Public API: LessonVisuals.render(hostElement, options)
 */
(function () {
  "use strict";

  const imageCache = new Map();
  const FONT = "Inter, Segoe UI, Arial, sans-serif";

  const safe = (value) =>
    window.UI ? window.UI.safeHtml(value == null ? "" : String(value)) : String(value == null ? "" : value);
  const attr = (value) => safe(value).replace(/"/g, "&quot;").replace(/'/g, "&#39;");
  const esc = (value) =>
    String(value == null ? "" : value)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");

  /** Break a long heading into a few short SVG lines. */
  function wrapText(value, maxChars, maxLines) {
    const words = String(value || "").trim().split(/\s+/).filter(Boolean);
    const lines = [];
    let current = "";
    for (const word of words) {
      if (!current) current = word;
      else if ((current + " " + word).length <= maxChars) current += " " + word;
      else {
        lines.push(current);
        current = word;
      }
    }
    if (current) lines.push(current);
    if (!lines.length) lines.push("");

    if (lines.length > maxLines) {
      const kept = lines.slice(0, maxLines);
      let last = kept[maxLines - 1];
      if (last.length > maxChars - 1) {
        last = last.slice(0, Math.max(1, maxChars - 1)).replace(/\s+\S*$/, "");
      }
      kept[maxLines - 1] = last + "…";
      return kept;
    }
    return lines;
  }

  function textBlock(lines, x, y, lineHeight, attributes) {
    const spans = lines
      .map((line, index) => `<tspan x="${x}" dy="${index === 0 ? 0 : lineHeight}">${esc(line)}</tspan>`)
      .join("");
    return `<text x="${x}" y="${y}" ${attributes || ""}>${spans}</text>`;
  }

  function dataUrl(svg) {
    return "data:image/svg+xml;charset=UTF-8," + encodeURIComponent(svg);
  }

  // ------------------------------------------------------------------ //
  // Diagram 1: the topic in the middle, the lesson headings around it.
  // ------------------------------------------------------------------ //
  function conceptMapSvg(topic, subject, sections) {
    const width = 900;
    const height = 430;
    const headings = (sections || [])
      .map((section) => (section && section.heading) || "")
      .filter(Boolean)
      .slice(0, 6);
    if (!headings.length) {
      headings.push("What it is", "Why it matters", "How it works", "Example", "Summary");
    }

    const leftCount = Math.ceil(headings.length / 2);
    const leftNodes = headings.slice(0, leftCount);
    const rightNodes = headings.slice(leftCount);
    const nodeWidth = 236;
    const nodeHeight = 78;
    const leftX = 34;
    const rightX = width - nodeWidth - 34;
    const centerX = width / 2;
    const centerY = 230;
    const centerWidth = 264;
    const centerHeight = 118;

    const spread = (count) => {
      if (count === 1) return [centerY - nodeHeight / 2];
      if (count === 2) return [132, 286];
      return [74, 196, 318];
    };

    const parts = [];
    parts.push(
      `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="0 0 ${width} ${height}" role="img" aria-label="${esc(
        "Concept map for " + topic
      )}">`
    );
    parts.push(
      `<defs>
        <linearGradient id="lv-center" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stop-color="#7c3aed"/>
          <stop offset="1" stop-color="#c084fc"/>
        </linearGradient>
        <linearGradient id="lv-node" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stop-color="#ffffff"/>
          <stop offset="1" stop-color="#fbfaff"/>
        </linearGradient>
      </defs>`
    );
    parts.push(`<rect width="${width}" height="${height}" rx="24" fill="#f7f5ff"/>`);
    parts.push(`<circle cx="826" cy="52" r="84" fill="#ede9fe" opacity="0.75"/>`);
    parts.push(`<circle cx="74" cy="390" r="54" fill="#ede9fe" opacity="0.55"/>`);
    parts.push(
      `<text x="36" y="46" font-family="${FONT}" font-size="16" font-weight="700" fill="#6d28d9">Concept map</text>`
    );
    parts.push(
      `<text x="36" y="69" font-family="${FONT}" font-size="12" fill="#7c6a9c">${esc(
        subject ? "How the ideas in " + subject + " fit together" : "How the main ideas fit together"
      )}</text>`
    );

    const drawNode = (heading, index, side, y) => {
      const x = side === "left" ? leftX : rightX;
      const startX = side === "left" ? centerX - centerWidth / 2 : centerX + centerWidth / 2;
      const endX = side === "left" ? x + nodeWidth : x;
      const endY = y + nodeHeight / 2;
      const midX = (startX + endX) / 2;
      parts.push(
        `<path d="M ${startX} ${centerY} C ${midX} ${centerY}, ${midX} ${endY}, ${endX} ${endY}" ` +
          `fill="none" stroke="#c4b5fd" stroke-width="2"/>`
      );
      parts.push(
        `<rect x="${x}" y="${y}" width="${nodeWidth}" height="${nodeHeight}" rx="14" ` +
          `fill="url(#lv-node)" stroke="#ddd6fe" stroke-width="1.5"/>`
      );
      parts.push(`<circle cx="${x + 25}" cy="${y + 24}" r="12" fill="#ede9fe"/>`);
      parts.push(
        `<text x="${x + 25}" y="${y + 28}" text-anchor="middle" font-family="${FONT}" ` +
          `font-size="12" font-weight="700" fill="#6d28d9">${index + 1}</text>`
      );
      const lines = wrapText(heading, 22, 2);
      const firstLineY = y + (lines.length === 1 ? 48 : 36);
      parts.push(
        textBlock(lines, x + 46, firstLineY, 20,
          `font-family="${FONT}" font-size="14" font-weight="600" fill="#4c1d95"`)
      );
    };

    const leftYs = spread(leftNodes.length);
    leftNodes.forEach((heading, index) => drawNode(heading, index, "left", leftYs[index]));
    const rightYs = spread(rightNodes.length);
    rightNodes.forEach((heading, index) =>
      drawNode(heading, leftNodes.length + index, "right", rightYs[index])
    );

    const centerLines = wrapText(topic, 20, 3);
    const firstCenterLine = centerY - ((centerLines.length - 1) * 24) / 2 + 7;
    parts.push(
      `<rect x="${centerX - centerWidth / 2}" y="${centerY - centerHeight / 2}" ` +
        `width="${centerWidth}" height="${centerHeight}" rx="22" fill="url(#lv-center)"/>`
    );
    parts.push(
      textBlock(centerLines, centerX, firstCenterLine, 24,
        `text-anchor="middle" font-family="${FONT}" font-size="19" font-weight="700" fill="#ffffff"`)
    );
    parts.push(
      `<text x="${width - 36}" y="${height - 18}" text-anchor="end" font-family="${FONT}" ` +
        `font-size="10" fill="#9c8eb8">Generated from this lesson</text>`
    );
    parts.push(`</svg>`);
    return parts.join("");
  }

  // ------------------------------------------------------------------ //
  // Diagram 2: the lesson headings as a numbered learning path.
  // ------------------------------------------------------------------ //
  function flowSvg(topic, sections) {
    const width = 900;
    const height = 306;
    const steps = (sections || [])
      .map((section) => (section && section.heading) || "")
      .filter(Boolean)
      .slice(0, 5);
    if (!steps.length) {
      steps.push("Understand the basics", "See an example", "Practice", "Review");
    }

    const boxWidth = steps.length >= 5 ? 140 : 150;
    const boxHeight = 102;
    const boxY = 126;
    const gap = steps.length > 1 ? (width - 100 - steps.length * boxWidth) / (steps.length - 1) : 0;

    const parts = [];
    parts.push(
      `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="0 0 ${width} ${height}" role="img" aria-label="${esc(
        "Learning path for " + topic
      )}">`
    );
    parts.push(
      `<defs>
        <linearGradient id="lv-step" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stop-color="#8b5cf6"/>
          <stop offset="1" stop-color="#c084fc"/>
        </linearGradient>
        <marker id="lv-arrow" markerWidth="8" markerHeight="8" refX="6" refY="3" orient="auto">
          <path d="M0,0 L6,3 L0,6 Z" fill="#c4b5fd"/>
        </marker>
      </defs>`
    );
    parts.push(`<rect width="${width}" height="${height}" rx="24" fill="#f7f5ff"/>`);
    parts.push(`<circle cx="60" cy="48" r="64" fill="#ede9fe" opacity="0.6"/>`);
    parts.push(
      `<text x="36" y="46" font-family="${FONT}" font-size="16" font-weight="700" fill="#6d28d9">Step-by-step path</text>`
    );
    parts.push(
      `<text x="36" y="69" font-family="${FONT}" font-size="12" fill="#7c6a9c">${esc(
        "Follow the lesson from the first idea to the summary"
      )}</text>`
    );

    steps.forEach((heading, index) => {
      const x = 50 + index * (boxWidth + gap);
      if (index > 0) {
        const arrowStart = x - gap + 4;
        const arrowEnd = x - 4;
        parts.push(
          `<line x1="${arrowStart}" y1="${boxY + boxHeight / 2}" x2="${arrowEnd}" y2="${
            boxY + boxHeight / 2
          }" stroke="#c4b5fd" stroke-width="2" marker-end="url(#lv-arrow)"/>`
        );
      }
      parts.push(`<circle cx="${x + boxWidth / 2}" cy="103" r="16" fill="url(#lv-step)"/>`);
      parts.push(
        `<text x="${x + boxWidth / 2}" y="108" text-anchor="middle" font-family="${FONT}" ` +
          `font-size="13" font-weight="700" fill="#ffffff">${index + 1}</text>`
      );
      parts.push(
        `<rect x="${x}" y="${boxY}" width="${boxWidth}" height="${boxHeight}" rx="14" ` +
          `fill="#ffffff" stroke="#ddd6fe" stroke-width="1.5"/>`
      );
      const lines = wrapText(heading, 17, 3);
      const firstLineY = boxY + boxHeight / 2 - ((lines.length - 1) * 18) / 2 + 5;
      parts.push(
        textBlock(lines, x + boxWidth / 2, firstLineY, 18,
          `text-anchor="middle" font-family="${FONT}" font-size="13" font-weight="600" fill="#4c1d95"`)
      );
    });

    parts.push(
      `<text x="${width - 36}" y="${height - 18}" text-anchor="end" font-family="${FONT}" ` +
        `font-size="10" fill="#9c8eb8">Generated from this lesson</text>`
    );
    parts.push(`</svg>`);
    return parts.join("");
  }

  // ------------------------------------------------------------------ //
  // Optional real images: Wikipedia page image + Wikimedia Commons search.
  // ------------------------------------------------------------------ //
  function apiUrl(base, params) {
    const query = Object.keys(params)
      .map((key) => encodeURIComponent(key) + "=" + encodeURIComponent(params[key]))
      .join("&");
    return base + "?" + query + "&format=json&origin=*";
  }

  async function fetchJson(url, timeoutMs) {
    if (typeof window.fetch !== "function") return null;
    const controller = typeof AbortController === "function" ? new AbortController() : null;
    const timer = setTimeout(() => {
      if (controller) controller.abort();
    }, timeoutMs || 7000);
    try {
      const response = await fetch(url, {
        signal: controller ? controller.signal : undefined,
        headers: { Accept: "application/json" },
      });
      if (!response.ok) return null;
      return await response.json();
    } catch (err) {
      return null;
    } finally {
      clearTimeout(timer);
    }
  }

  const BLOCKED_IMAGE_WORDS = /\b(logo|icon|favicon|banner|screenshot|seal|coat of arms|flag)\b/i;

  // Search engines happily return an article that shares one common word with
  // a topic but has nothing to do with it ("CSS Basics" -> "Ad blocking").
  // Requiring a meaningful word overlap keeps the gallery on-subject.
  const STOP_WORDS = new Set(
    ("the and for with from into onto about this that these those your you its " +
      "are was were has have had not but all any can may will use using based over " +
      "under between through during before after above below more most some such " +
      "than then them they their there here when where which while who whom whose " +
      "why how what also just only very much many each other another same own both " +
      "few getting started")
      .split(/\s+/)
  );

  function topicTokens(value) {
    return String(value || "")
      .toLowerCase()
      .replace(/&/g, " and ")
      .split(/[^a-z0-9]+/)
      .filter((word) => word.length >= 3 && !STOP_WORDS.has(word));
  }

  function tokenMatches(a, b) {
    if (a === b) return true;
    // "array" / "arrays", "selector" / "selectors", "class" / "classes".
    return a.length >= 4 && b.length >= 4 && (a.startsWith(b) || b.startsWith(a));
  }

  function sharesRelevantToken(text, relevantTokens) {
    if (!relevantTokens || !relevantTokens.length) return true;
    const words = topicTokens(text);
    return words.some((word) => relevantTokens.some((token) => tokenMatches(word, token)));
  }

  function captionFromTitle(title) {
    return String(title || "")
      .replace(/^File:/i, "")
      .replace(/\.(svg|png|jpe?g|gif|webp|tiff?)$/i, "")
      .replace(/[_-]+/g, " ")
      .replace(/\s+/g, " ")
      .trim()
      .slice(0, 90);
  }

  async function searchCommons(query, limit) {
    if (!query) return [];
    const url = apiUrl("https://commons.wikimedia.org/w/api.php", {
      action: "query",
      generator: "search",
      gsrsearch: "filetype:bitmap " + query,
      gsrnamespace: "6",
      gsrlimit: String(limit || 5),
      prop: "imageinfo",
      iiprop: "url|mime|size",
      iiurlwidth: "900",
    });
    const data = await fetchJson(url);
    const pages = data && data.query && data.query.pages ? Object.values(data.query.pages) : [];
    return pages
      .sort((a, b) => (Number(a.index) || 0) - (Number(b.index) || 0))
      .map((page) => {
        const info = (page.imageinfo || [])[0] || {};
        return {
          url: info.thumburl || info.url || "",
          page: info.descriptionurl || "",
          caption: captionFromTitle(page.title || ""),
          width: Number(info.width) || 0,
          mime: String(info.mime || ""),
          source: "Wikimedia Commons",
        };
      })
      .filter(
        (image) =>
          /^https:\/\//i.test(image.url) &&
          /^image\//i.test(image.mime) &&
          image.width >= 400 &&
          image.caption
      );
  }

  /**
   * The first useful Wikipedia search hit for a query. Disambiguation pages are
   * skipped because they have no article images of their own.
   */
  async function wikipediaSearchPage(query, relevantTokens) {
    if (!query) return null;
    const searchUrl = apiUrl("https://en.wikipedia.org/w/api.php", {
      action: "query",
      generator: "search",
      gsrsearch: query,
      gsrlimit: "5",
      prop: "info",
      inprop: "url",
    });
    const data = await fetchJson(searchUrl);
    const pages = (data && data.query && data.query.pages ? Object.values(data.query.pages) : [])
      .sort((a, b) => (Number(a.index) || 0) - (Number(b.index) || 0))
      .filter((page) => page.title && !/\(disambiguation\)$/i.test(page.title));
    return (
      pages.find((page) => sharesRelevantToken(page.title, relevantTokens)) ||
      (relevantTokens && relevantTokens.length ? null : pages[0]) ||
      null
    );
  }

  /**
   * The images used inside a Wikipedia article. They are usually diagrams and
   * photos chosen by editors for exactly this concept, so they make much better
   * lesson illustrations than a plain keyword search.
   */
  async function wikipediaMediaImages(page) {
    if (!page || !page.title) return [];
    const title = String(page.title).replace(/ /g, "_");
    const media = await fetchJson(
      "https://en.wikipedia.org/api/rest_v1/page/media-list/" + encodeURIComponent(title)
    );
    const items = (media && media.items) || [];
    return items
      .filter(
        (item) =>
          item &&
          item.type === "image" &&
          item.srcset &&
          item.srcset.length &&
          !BLOCKED_IMAGE_WORDS.test(String(item.title || ""))
      )
      .sort((a, b) => (b.leadImage ? 1 : 0) - (a.leadImage ? 1 : 0))
      .map((item) => {
        const src = item.srcset[item.srcset.length - 1].src || "";
        const url = src.startsWith("//") ? "https:" + src : src;
        const caption =
          (item.caption && item.caption.text) || captionFromTitle(item.title);
        return {
          url,
          page: "https://commons.wikimedia.org/wiki/" + String(item.title || "").replace(/ /g, "_"),
          caption: String(caption || "").replace(/\s+/g, " ").trim().slice(0, 120),
          source: "Wikipedia",
        };
      })
      .filter((image) => /^https:\/\//i.test(image.url) && image.caption);
  }

  // Topics such as "Fundamentals of C" or "Introduction to X" are too generic
  // to search on their own: the first hit is often an unrelated article that
  // happens to use the same word. Qualify those with the subject first.
  const GENERIC_TOPIC = /\b(fundamentals?|foundations?|introduction|intro|basics?|overview|concepts?|principles?|advanced|applications?|essentials?|getting started)\b/i;

  /**
   * Specific topic first, subject only as a fallback. Searching "Arrays &
   * Strings C Programming" ranks the broad C article first and its book
   * covers, while "Arrays & Strings" finds the array article and its
   * explanatory diagrams. Generic topics are the exception.
   */
  async function wikipediaArticleImages(topic, subject) {
    if (!topic) return [];
    const relevantTokens = topicTokens(topic + " " + subject);
    const queries = [];
    if (subject && GENERIC_TOPIC.test(topic)) queries.push(topic + " " + subject);
    queries.push(topic);
    if (subject && !GENERIC_TOPIC.test(topic)) queries.push(topic + " " + subject);
    // Drop generic words such as "basics" and search the remaining key terms,
    // e.g. "CSS Basics & Selectors" -> "css selectors" -> the CSS article.
    const specificQuery = topicTokens(topic)
      .filter((word) => !GENERIC_TOPIC.test(word))
      .join(" ");
    if (specificQuery && specificQuery !== topic) queries.push(specificQuery);
    if (subject) queries.push(subject);
    for (const query of [...new Set(queries)]) {
      const page = await wikipediaSearchPage(query, relevantTokens);
      if (!page) continue;
      const images = await wikipediaMediaImages(page);
      if (images.length) return images;
    }
    return [];
  }

  async function loadTopicImages(topic, subject) {
    const key = (topic + "|" + subject).toLowerCase();
    if (imageCache.has(key)) return imageCache.get(key);

    // Wikipedia article images are curated for the concept, so use them first.
    // A plain Commons search is only a fallback: it is useful for topics with
    // no article images but noisy for words that also have everyday meanings.
    let images = [];
    try {
      images = await wikipediaArticleImages(topic, subject);
    } catch (err) {
      images = [];
    }
    if (images.length < 2) {
      try {
        const relevantTokens = topicTokens(topic + " " + subject);
        const commons = await searchCommons(topic, 5);
        images = images.concat(
          relevantTokens.length
            ? commons.filter((image) => sharesRelevantToken(image.caption, relevantTokens))
            : commons
        );
      } catch (err) {
        /* the generated diagrams still explain the lesson */
      }
    }

    const seen = new Set();
    const unique = images.filter((image) => {
      if (!image || !image.url) return false;
      if (BLOCKED_IMAGE_WORDS.test(image.caption || "")) return false;
      const keyUrl = image.url.split("?")[0].toLowerCase();
      if (seen.has(keyUrl)) return false;
      seen.add(keyUrl);
      return true;
    });

    const finalImages = unique.slice(0, 3);
    imageCache.set(key, finalImages);
    return finalImages;
  }

  function photoFigure(image) {
    return `
      <div class="col-md-4">
        <figure class="lesson-figure h-100">
          <a href="${attr(image.page || image.url)}" target="_blank" rel="noopener noreferrer">
            <img class="lesson-figure-img lesson-photo" src="${attr(image.url)}"
                 alt="${attr(image.caption)}" loading="lazy" referrerpolicy="no-referrer" />
          </a>
          <figcaption class="lesson-figure-caption">
            ${safe(image.caption)}
            <span><i class="bi bi-globe2 me-1"></i>${safe(image.source || "Wikimedia Commons")}</span>
          </figcaption>
        </figure>
      </div>`;
  }

  function render(host, options) {
    if (!host) return;
    const opts = options || {};
    const topic = String(opts.topicName || "this topic");
    const subject = String(opts.subjectName || "");
    const sections = Array.isArray(opts.sections) ? opts.sections : [];
    const label = opts.topicNumber ? `Topic ${opts.topicNumber}: ${topic}` : topic;

    const conceptMap = dataUrl(conceptMapSvg(topic, subject, sections));
    const flow = dataUrl(flowSvg(topic, sections));

    host.innerHTML = `
      <div class="lesson-visuals mb-3">
        <div class="d-flex justify-content-between align-items-center gap-2 flex-wrap mb-2">
          <div>
            <div class="fw-bold small text-uppercase text-muted">Visual guide</div>
            <div class="text-muted" style="font-size:.78rem">
              Diagrams built from <strong>${safe(label)}</strong>, plus related topic images, to make the ideas easier to understand.
            </div>
          </div>
          <span class="badge badge-soft-green"><i class="bi bi-images me-1"></i>Lesson images</span>
        </div>
        <div class="row g-3">
          <div class="col-lg-6">
            <figure class="lesson-figure h-100">
              <img class="lesson-figure-img lesson-diagram" src="${attr(conceptMap)}"
                   alt="${attr("Concept map for " + topic)}" loading="lazy" />
              <figcaption class="lesson-figure-caption">
                Concept map - how the main ideas connect
                <span><i class="bi bi-diagram-3 me-1"></i>Generated from this lesson</span>
              </figcaption>
            </figure>
          </div>
          <div class="col-lg-6">
            <figure class="lesson-figure h-100">
              <img class="lesson-figure-img lesson-diagram" src="${attr(flow)}"
                   alt="${attr("Learning path for " + topic)}" loading="lazy" />
              <figcaption class="lesson-figure-caption">
                Learning path - the order to follow
                <span><i class="bi bi-signpost-split me-1"></i>Generated from this lesson</span>
              </figcaption>
            </figure>
          </div>
        </div>
        <div class="row g-3 mt-1" id="lesson-photo-gallery"></div>
      </div>`;

    const gallery = host.querySelector("#lesson-photo-gallery");
    if (!gallery) return;

    loadTopicImages(topic, subject).then((images) => {
      if (!images.length || !gallery.isConnected) return;
      gallery.innerHTML = `
        <div class="col-12">
          <div class="fw-bold small text-uppercase text-muted mt-2 mb-1">
            <i class="bi bi-camera me-1"></i>Topic images
          </div>
          <div class="text-muted" style="font-size:.75rem">
            Pictures and diagrams related to ${safe(topic)}.
          </div>
        </div>
        ${images.map(photoFigure).join("")}`;
      gallery.querySelectorAll("img").forEach((image) => {
        image.addEventListener("error", () => {
          const figure = image.closest("figure");
          if (figure) {
            const col = figure.closest(".col-md-4");
            if (col) col.remove();
            else figure.remove();
          }
          if (!gallery.querySelector(".col-md-4")) gallery.innerHTML = "";
        });
      });
    });
  }

  window.LessonVisuals = { render };
})();
