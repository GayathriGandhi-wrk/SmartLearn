"""
Short "video quest" questions for the adaptive test.

The first questions of a learned check are answered from a 30- or 60-second
clip of a video the student has already watched. This module cuts the captions
into distinct, non-overlapping windows, asks the normal question generator for
one multiple-choice question per window, and falls back to a deterministic
cloze built from the window's own words when no model is configured.

Every returned question therefore has a real clip behind it: ``video_url``,
``start_seconds`` and ``end_seconds`` tell the test screen exactly what to play,
and no two questions in a batch share a window.
"""

import logging
import random
import re

from app.content_extractor import (
    ContentExtractorService,
    normalise_url,
    tidy,
    video_id,
)
from app.question_generator import QuestionGeneratorService, normalize

logger = logging.getLogger("video_quiz")

# The two clip lengths a video quest can use. They are mixed so the first five
# questions do not all feel identical: 30s, 60s, 30s, 60s, 30s.
CLIP_LENGTHS = (30, 60)
MAX_QUESTIONS = 5
MAX_VIDEOS = 3

# A window with less than this is usually an intro, a title card or a pause,
# not something a question can fairly be written from.
MIN_WINDOW_CHARS = 90
MIN_WINDOW_WORDS = 18
MIN_SENTENCE_WORDS = 8
MAX_SENTENCE_WORDS = 40

# Words that carry no answer on their own. Keeping them out of the cloze target
# and the distractors is what makes the fallback question feel deliberate
# rather than like a random word was deleted from the transcript.
STOPWORDS = frozenset((
    "about", "above", "after", "again", "against", "almost", "along",
    "already", "also", "although", "always", "among", "another", "anything",
    "around", "back", "because", "been", "before", "being", "below",
    "between", "both", "call", "called", "came", "can", "cannot", "come",
    "comes", "could", "does", "doing", "done", "down", "each", "even",
    "every", "first", "from", "going", "good", "got", "great", "have",
    "having", "here", "into", "just", "know", "last", "later", "least",
    "less", "like", "look", "looks", "made", "make", "makes", "many",
    "maybe", "more", "most", "much", "must", "need", "next", "nothing",
    "now", "okay", "once", "one", "only", "other", "our", "over", "part",
    "really", "right", "said", "same", "say", "says", "see", "should",
    "since", "some", "something", "still", "such", "take", "than", "that",
    "their", "them", "then", "there", "these", "they", "thing", "things",
    "think", "this", "those", "through", "time", "together", "too", "under",
    "until", "very", "want", "way", "well", "went", "were", "what", "when",
    "where", "which", "while", "will", "with", "would", "your", "you",
))


def _clock(seconds) -> str:
    """A clip position as m:ss, for the prompt only."""
    total = max(0, int(seconds or 0))
    return f"{total // 60}:{total % 60:02d}"


def _positive_int(value):
    try:
        number = int(float(value))
    except (TypeError, ValueError):
        return None
    return number if number > 0 else None


def _content_words(text) -> list:
    """Lowercase words that can carry meaning, in the order they appear."""
    return [word for word in re.findall(r"[a-z][a-z-]{2,}", str(text or "").lower())
            if len(word) >= 4 and word not in STOPWORDS]


class VideoQuizService:
    """Builds one grounded MCQ for each short clip of a watched video."""

    def __init__(self, extractor=None, generator=None):
        self.extractor = extractor or ContentExtractorService()
        self.generator = generator or QuestionGeneratorService()

    # ------------------------------------------------------------------ #
    def generate(self, videos, topic: str = "", subject: str = "",
                 difficulty: str = "BEGINNER", count: int = 5,
                 avoid=None, provider: str = None) -> dict:
        """
        Returns up to ``count`` clip questions.

        ``videos`` is a list of ``{"url", "title", "watched_seconds"}`` entries
        for videos this student has already played in the topic. Only the part
        up to ``watched_seconds`` is used, so a question can never test a part
        of the lesson the student has not seen.
        """
        topic = (topic or "").strip()
        subject = (subject or "").strip()
        difficulty = (difficulty or "BEGINNER").strip().upper()
        try:
            count = int(count or MAX_QUESTIONS)
        except (TypeError, ValueError):
            count = MAX_QUESTIONS
        count = max(1, min(count, MAX_QUESTIONS))
        avoid_norm = {normalize(item) for item in (avoid or []) if item}

        windows = self._distinct(self._candidates(videos))
        chosen = self._spread(windows, count)
        chosen = self._mix_selected(chosen, windows)

        ai_ready = self._ai_ready(provider)
        questions = []
        ai_used = False
        cloze_used = False
        for window in chosen:
            if len(questions) >= count:
                break
            question = None
            if ai_ready:
                question = self._ai_question(window, topic, subject, difficulty,
                                             avoid_norm, provider)
                ai_used = ai_used or bool(question)
            if not question:
                question = self._cloze_question(window, topic, subject, difficulty)
                cloze_used = cloze_used or bool(question)
            if not question:
                continue

            key = normalize(question.get("question_text"))
            if not key or key in avoid_norm:
                continue

            question.update({
                "video_url": window["url"],
                "video_title": window["title"],
                "start_seconds": window["start"],
                "end_seconds": window["end"],
                "clip_seconds": window["clip"],
            })
            questions.append(question)
            avoid_norm.add(key)

        if ai_used and cloze_used:
            used_provider = "ai+cloze"
        elif ai_used:
            used_provider = "ai"
        else:
            used_provider = "cloze"

        return {
            "available": bool(questions),
            "questions": questions,
            "provider": used_provider,
            "count": len(questions),
        }

    # ------------------------------------------------------------------ #
    def _ai_ready(self, provider) -> bool:
        """True when a real model is configured, so the loop can skip templates."""
        name = (provider or self.generator.provider or "").lower()
        if name == "gemini":
            return self.generator._has_real_key(self.generator.gemini_key)
        if name == "openai":
            return self.generator._has_real_key(self.generator.openai_key)
        return False

    def _candidates(self, videos) -> list:
        """Every usable 30s/60s window across the supplied videos."""
        candidates = []
        seen_urls = set()
        for raw in (videos or [])[:MAX_VIDEOS]:
            if not isinstance(raw, dict):
                continue
            url = normalise_url(str(raw.get("url") or raw.get("video_url") or ""))
            if not url or url in seen_urls or not video_id(url):
                continue
            seen_urls.add(url)

            cues = self.extractor.cues(url)
            if not cues:
                logger.info("No captions for video quest source %s", url)
                continue

            title = tidy(str(raw.get("title") or raw.get("video_title") or ""))[:200]
            watched = _positive_int(raw.get("watched_seconds"))
            candidates.extend(self._windows(url, title, cues, watched))
        return candidates

    def _windows(self, url: str, title: str, cues: list, watched) -> list:
        """
        Cuts the watched part of a video into 30-second windows.

        Starting from 30s windows guarantees the batch can still reach the
        requested count on a short video. Some neighbouring windows are merged
        into 60s clips later, once the spread selection knows which windows it
        is keeping.
        """
        total = max(float(cue[0]) + float(cue[1] or 0) for cue in cues)
        limit = total if watched is None else min(total, float(watched))
        if limit < CLIP_LENGTHS[0]:
            return []

        windows = []
        cursor = max(0.0, float(cues[0][0]))
        while cursor + CLIP_LENGTHS[0] <= limit:
            end = cursor + CLIP_LENGTHS[0]
            text = tidy(" ".join(
                cue[2] for cue in cues if cursor <= float(cue[0]) < end))
            if (len(text) >= MIN_WINDOW_CHARS
                    and len(text.split()) >= MIN_WINDOW_WORDS):
                windows.append({
                    "url": url,
                    "title": title,
                    "start": int(round(cursor)),
                    "end": int(round(end)),
                    "clip": CLIP_LENGTHS[0],
                    "text": text,
                })
            cursor = end
        return windows

    @staticmethod
    def _distinct(windows: list) -> list:
        """Drops windows whose transcript is a repeat of an earlier one."""
        seen = set()
        out = []
        for window in windows:
            key = normalize(window.get("text"))
            if not key or key in seen:
                continue
            seen.add(key)
            out.append(window)
        return out

    @staticmethod
    def _spread(windows: list, count: int) -> list:
        """
        Picks windows from different videos and different parts of each video.

        Taking the first five windows would put every question in the opening
        minute. Instead the middle of each video is taken first, then the middle
        of what remains, round-robin between videos, which spreads the quests
        across the whole watched lesson.
        """
        if not windows:
            return []

        grouped = {}
        for window in windows:
            grouped.setdefault(window["url"], []).append(window)
        for items in grouped.values():
            items.sort(key=lambda item: item["start"])

        selected = []
        queues = list(grouped.values())
        while len(selected) < count and any(queues):
            for items in queues:
                if not items or len(selected) >= count:
                    continue
                selected.append(items.pop(len(items) // 2))
        return selected

    @staticmethod
    def _mix_selected(chosen: list, windows: list) -> list:
        """
        Turns one neighbouring pair of 30s windows into a 60s clip.

        The pair is replaced by the merged clip plus a different unused window,
        so the batch keeps its size. When no contiguous pair was selected, the
        questions stay 30s clips; either length is a valid video quest.
        """
        if len(chosen) < 2:
            return chosen

        ordered = sorted(chosen, key=lambda window: (window["url"], window["start"]))
        selected_keys = {(window["url"], window["start"]) for window in ordered}
        for index in range(len(ordered) - 1):
            left, right = ordered[index], ordered[index + 1]
            if (left["url"] != right["url"] or left["end"] != right["start"]
                    or left["clip"] != CLIP_LENGTHS[0]
                    or right["clip"] != CLIP_LENGTHS[0]):
                continue

            merged = {
                "url": left["url"],
                "title": left["title"],
                "start": left["start"],
                "end": right["end"],
                "clip": CLIP_LENGTHS[1],
                "text": tidy(left["text"] + " " + right["text"]),
            }
            replacement = next(
                (window for window in windows
                 if (window["url"], window["start"]) not in selected_keys
                 and not (window["url"] == merged["url"]
                          and window["start"] < merged["end"]
                          and merged["start"] < window["end"])),
                None)
            if replacement is None:
                return ordered

            rest = [window for window in ordered
                    if window is not left and window is not right]
            rest.extend((merged, replacement))
            return sorted(rest, key=lambda window: (window["url"], window["start"]))
        return ordered

    # ------------------------------------------------------------------ #
    def _ai_question(self, window: dict, topic: str, subject: str,
                     difficulty: str, avoid_norm: set, provider: str):
        """One model-written MCQ grounded in the window's transcript."""
        concept = (
            f"{topic or 'the lesson'} - only what is said in the "
            f"{window['clip']}-second clip from {_clock(window['start'])} "
            f"to {_clock(window['end'])}"
        )
        try:
            result = self.generator.generate(
                topic=topic or "this topic",
                subject=subject,
                resource_title=window["title"],
                difficulty=difficulty,
                count=1,
                avoid=list(avoid_norm)[:20],
                provider=provider,
                concept=concept,
                source_content=window["text"],
                types=["MCQ"],
            )
        except Exception as exc:  # noqa: BLE001 - fall back to the cloze question
            logger.warning("Video question generation failed: %s", exc)
            return None

        # "template" means no model was reachable; its generic topic question
        # would not be about the clip, so the grounded cloze is used instead.
        if not result.get("questions") or result.get("provider") == "template":
            return None

        item = result["questions"][0]
        if not self._grounded(item, window["text"]):
            return None
        return {
            "question_text": item["question_text"],
            "option_a": item["option_a"],
            "option_b": item["option_b"],
            "option_c": item["option_c"],
            "option_d": item["option_d"],
            "correct_answer": item["correct_answer"],
            "question_type": "MCQ",
            "explanation": item.get("explanation")
            or "The answer is stated in the clip.",
            "difficulty": item.get("difficulty") or difficulty,
        }

    @staticmethod
    def _grounded(item: dict, text: str) -> bool:
        """
        True when the correct option is actually supported by the clip.

        A model that ignores the transcript tends to write a question about the
        wider topic, and its correct option shares little or no vocabulary with
        the window. Checking the answer, not the question stem, keeps a generic
        question from being presented as one about the clip.
        """
        letter = str(item.get("correct_answer") or "").lower()
        answer = str(item.get(f"option_{letter}") or "")
        answer_words = set(_content_words(answer))
        if not answer_words:
            return False
        clip_words = set(_content_words(text))
        overlap = answer_words & clip_words
        return len(overlap) >= max(1, int(len(answer_words) * 0.4))

    # ------------------------------------------------------------------ #
    def _cloze_question(self, window: dict, topic: str, subject: str,
                        difficulty: str):
        """A deterministic question built only from the window's own words."""
        rng = random.Random(f"{window['url']}#{window['start']}")
        for sentence in self._sentences(window["text"]):
            target = self._target_word(sentence, topic)
            if not target:
                continue

            pattern = re.compile(r"\b" + re.escape(target) + r"\b", re.I)
            if len(pattern.findall(sentence)) != 1:
                continue
            blanked = pattern.sub("____", sentence, count=1)
            if "____" not in blanked:
                continue

            target = target.lower()
            distractors = self._distractors(
                window["text"], sentence, target, topic, subject, rng)
            if len(distractors) < 3:
                continue

            options = [target] + distractors[:3]
            rng.shuffle(options)
            letters = ("A", "B", "C", "D")
            correct = letters[options.index(target)]
            return {
                "question_text": (
                    "In the clip, which word completes this line? "
                    f"\u201c{blanked}\u201d"
                )[:1000],
                "option_a": options[0][:500],
                "option_b": options[1][:500],
                "option_c": options[2][:500],
                "option_d": options[3][:500],
                "correct_answer": correct,
                "question_type": "MCQ",
                "explanation": f"The clip says: \u201c{sentence}\u201d"[:1000],
                "difficulty": difficulty,
            }
        return None

    @staticmethod
    def _sentences(text: str) -> list:
        """Candidate sentences, best length first; auto-captions may lack stops."""
        parts = [part.strip() for part in re.split(r"(?<=[.!?])\s+", text)
                 if part.strip()]
        if not any(len(part.split()) >= MIN_SENTENCE_WORDS for part in parts):
            # YouTube's auto-captions often have no punctuation at all, so fall
            # back to word chunks rather than refusing to make a question.
            words = text.split()
            parts = [" ".join(words[i:i + 24])
                     for i in range(0, len(words), 24)]

        expanded = []
        for part in parts:
            words = part.split()
            if len(words) > MAX_SENTENCE_WORDS:
                expanded.extend(" ".join(words[i:i + 24])
                                for i in range(0, len(words), 24))
            else:
                expanded.append(part)

        usable = [part for part in expanded
                  if MIN_SENTENCE_WORDS <= len(part.split()) <= MAX_SENTENCE_WORDS]
        usable.sort(key=lambda part: abs(len(part.split()) - 16))
        return usable[:8]

    @staticmethod
    def _target_word(sentence: str, topic: str) -> str:
        """The most distinctive word that appears exactly once in the sentence."""
        words = re.findall(r"[A-Za-z][A-Za-z-]{4,}", sentence)
        topic_words = set(_content_words(topic))
        counts = {}
        original = {}
        for word in words:
            lower = word.lower()
            if lower in STOPWORDS or lower in topic_words:
                continue
            counts[lower] = counts.get(lower, 0) + 1
            original.setdefault(lower, word)

        unique = [word for word, seen in counts.items() if seen == 1]
        pool = unique or list(counts)
        if not pool:
            return ""
        return original[max(pool, key=len)]

    @staticmethod
    def _distractors(text: str, sentence: str, target: str, topic: str,
                     subject: str, rng) -> list:
        """Three plausible words from the same clip, never the answer."""
        blocked = set(_content_words(topic)) | set(_content_words(subject))
        blocked.add(target.lower())
        sentence_words = set(re.findall(r"[a-z][a-z-]{4,}", sentence.lower()))

        def collect(skip_sentence: bool) -> list:
            out = []
            seen = set()
            for word in re.findall(r"[A-Za-z][A-Za-z-]{4,}", text):
                lower = word.lower()
                if (lower in blocked or lower in STOPWORDS or lower in seen
                        or (skip_sentence and lower in sentence_words)):
                    continue
                seen.add(lower)
                out.append(lower)
            return out

        # Words from elsewhere in the clip are the fairest distractors because
        # they sound like the lesson. If the clip is too short for three of
        # those, words from the same sentence are still better than none.
        pool = collect(skip_sentence=True)
        if len(pool) < 3:
            pool = collect(skip_sentence=False)
        if len(pool) < 3:
            return []

        target_len = len(target)
        pool.sort(key=lambda word: abs(len(word) - target_len))
        near = pool[:max(6, len(pool) // 2)]
        rng.shuffle(near)
        return near[:3]
