"""
AI-generated weakness summaries for completed adaptive tests.

My Results no longer has to show a bare list of weak topics. This service
sends a compact picture of the quiz (score, difficulty breakdown and the
questions the student actually missed) to Gemini or OpenAI and returns one
short, encouraging paragraph explaining why the result went the way it did
and what to study next.

A deterministic, equally encouraging summary is written when no API key is
configured or the provider is unreachable, so the results page always has
useful feedback to display.
"""

import json
import logging
import os
import re

logger = logging.getLogger("weakness_summarizer")

SYSTEM_PROMPT = (
    "You are a supportive tutor writing feedback for a student who just finished "
    "an adaptive quiz. Using ONLY the quiz data supplied, write ONE short paragraph "
    "of at most 80 words. Begin with genuine encouragement, explain in plain "
    "language why they struggled (name the weakest difficulty levels and any "
    "specific concepts visible in the missed questions), and finish with two "
    "concrete next study steps. Do not use markdown, bullet points, headings, "
    "emojis or invented details. Speak directly to the student."
)

# The prompt only needs the questions that caused lost marks. Long question
# banks would waste context and make the advice less specific.
MAX_MISSED_QUESTIONS = 8
MAX_QUESTION_CHARS = 220
MAX_SUMMARY_CHARS = 650


def _as_number(value, default=0.0) -> float:
    try:
        return float(value)
    except (TypeError, ValueError):
        return default


def _as_int(value, default=0) -> int:
    try:
        return int(float(value))
    except (TypeError, ValueError):
        return default


def _shorten(text, limit: int) -> str:
    """Trim a question without cutting a word in half."""
    cleaned = re.sub(r"\s+", " ", str(text or "")).strip()
    if len(cleaned) <= limit:
        return cleaned
    return cleaned[:limit].rsplit(" ", 1)[0].rstrip(" ,;:") + "..."


class WeaknessSummaryService:
    """Writes a short weakness narrative via Gemini / OpenAI / offline rules."""

    def __init__(self):
        self.provider = os.environ.get("WEAKNESS_PROVIDER", "gemini").lower()
        self.gemini_key = os.environ.get("GEMINI_API_KEY", "")
        self.openai_key = os.environ.get("OPENAI_API_KEY", "")
        self.model = os.environ.get("WEAKNESS_MODEL", "gemini-2.5-flash")
        self.openai_model = os.environ.get("WEAKNESS_OPENAI_MODEL", "gpt-4o-mini")

    @staticmethod
    def _has_real_key(key: str) -> bool:
        return bool(key) and "your-" not in key and "here" not in key

    # ------------------------------------------------------------------ #
    def summarize(self, payload: dict) -> dict:
        """Return {"summary", "provider", "available"} for a quiz result."""
        stats = self._build_stats(payload or {})
        key = self.gemini_key if self.provider == "gemini" else self.openai_key
        provider = self.provider if self._has_real_key(key) else "rule"
        text = ""

        if provider != "rule":
            try:
                text = (self._gemini(stats) if provider == "gemini"
                        else self._openai(stats))
            except Exception as exc:
                logger.warning("Weakness summary via %s failed: %s", provider, exc)
                provider = "rule"

        if not text:
            provider = "rule"
            text = self._fallback(stats)

        return {
            "summary": self._clean(text),
            "provider": provider,
            "available": True,
        }

    # ------------------------------------------------------------------ #
    def _build_stats(self, payload: dict) -> dict:
        """Normalise the Spring payload into a small, prompt-friendly summary."""
        questions = payload.get("questions") or []
        if not isinstance(questions, list):
            questions = []

        # Prefer the full per-difficulty counts supplied by Spring. When they
        # are absent (older callers or direct tests), derive them from the
        # questions instead so the prompt still has difficulty context.
        breakdown = {}
        provided = payload.get("difficulty_breakdown")
        if isinstance(provided, list):
            for row in provided:
                if not isinstance(row, dict):
                    continue
                difficulty = str(row.get("difficulty") or "UNKNOWN").strip().upper()
                bucket = breakdown.setdefault(difficulty, {"total": 0, "correct": 0})
                bucket["total"] += _as_int(row.get("total"), 0)
                bucket["correct"] += _as_int(row.get("correct"), 0)

        has_breakdown = bool(breakdown)
        missed = []
        for row in questions:
            if not isinstance(row, dict):
                continue
            difficulty = str(row.get("difficulty") or "UNKNOWN").strip().upper()
            correct = bool(row.get("correct", row.get("is_correct", False)))
            skipped = bool(row.get("skipped", row.get("not_attempted", False)))
            if not has_breakdown:
                bucket = breakdown.setdefault(difficulty, {"total": 0, "correct": 0})
                bucket["total"] += 1
                if correct:
                    bucket["correct"] += 1
            if correct or len(missed) >= MAX_MISSED_QUESTIONS:
                continue
            missed.append({
                "question_text": _shorten(row.get("question_text"), MAX_QUESTION_CHARS),
                "difficulty": difficulty,
                "status": "Skipped" if skipped else "Incorrect",
                "correct_answer": _shorten(row.get("correct_answer"), 120),
                "explanation": _shorten(row.get("explanation"), 180),
            })

        difficulty_breakdown = []
        for difficulty, values in sorted(breakdown.items()):
            total = values["total"]
            accuracy = round(values["correct"] * 100.0 / total, 1) if total else 0.0
            difficulty_breakdown.append({
                "difficulty": difficulty,
                "correct": values["correct"],
                "total": total,
                "accuracy": accuracy,
            })

        weak_areas = [d for d in difficulty_breakdown if d["accuracy"] < 60]
        weak_areas.sort(key=lambda d: d["accuracy"])

        return {
            "title": str(payload.get("title") or "Adaptive Test").strip(),
            "percentage": round(_as_number(payload.get("percentage")), 1),
            "grade": str(payload.get("grade") or "-").strip(),
            "total_questions": _as_int(payload.get("total_questions")),
            "correct_count": _as_int(payload.get("correct_count")),
            "incorrect_count": _as_int(payload.get("incorrect_count")),
            "skipped_count": _as_int(payload.get("skipped_count")),
            "difficulty_breakdown": difficulty_breakdown,
            "weak_areas": weak_areas,
            "missed_questions": missed,
        }

    # ------------------------------------------------------------------ #
    def _gemini(self, stats: dict) -> str:
        from google import genai

        client = genai.Client(api_key=self.gemini_key)
        response = client.models.generate_content(
            model=self.model,
            contents=(SYSTEM_PROMPT + "\n\nQUIZ RESULT (JSON):\n"
                      + json.dumps(stats, ensure_ascii=False)),
        )
        return response.text or ""

    def _openai(self, stats: dict) -> str:
        from openai import OpenAI

        client = OpenAI(api_key=self.openai_key)
        response = client.chat.completions.create(
            model=self.openai_model,
            messages=[
                {"role": "system", "content": SYSTEM_PROMPT},
                {"role": "user", "content": json.dumps(stats, ensure_ascii=False)},
            ],
            temperature=0.7,
            max_tokens=220,
        )
        return response.choices[0].message.content or ""

    # ------------------------------------------------------------------ #
    def _fallback(self, stats: dict) -> str:
        """Rule-based feedback used offline or when the provider fails."""
        pct = stats["percentage"]
        grade = stats["grade"]
        total = stats["total_questions"]
        correct = stats["correct_count"]
        skipped = stats["skipped_count"]
        weak = stats["weak_areas"]
        title = stats["title"]

        opening = (f"You scored {pct:.0f}% (grade {grade}) with {correct} of {total} "
                   f"questions correct in {title}.")

        if weak:
            focus = "The biggest drop was at " + ", ".join(
                f"{w['difficulty'].title()} level ({w['accuracy']:.0f}%)"
                for w in weak[:2]
            ) + "."
        elif pct >= 80:
            focus = "Your answers were steady across the difficulty levels."
        else:
            focus = "Your errors were spread across the difficulty levels."

        if skipped:
            focus += (f" You left {skipped} question{'s' if skipped != 1 else ''} "
                      "unanswered, which cost you easy marks.")

        concepts = [q["question_text"] for q in stats["missed_questions"][:2]
                    if q["question_text"]]
        if concepts:
            focus += " Review this too: " + "; ".join(concepts) + "."

        if weak:
            target = weak[0]["difficulty"].title()
            next_step = (f"Re-read the explanations for your wrong answers, then re-practise "
                         f"{target} questions in {title} until you clear 70% before moving up.")
        elif pct >= 80:
            next_step = "Try Advanced or Final tests to stretch yourself further."
        else:
            next_step = ("Work through the detailed review below, then retake the same "
                         "difficulty until you consistently clear 70%.")

        return (f"{opening} {focus} {next_step} Keep going - every retry makes "
                "these ideas stick.")

    @staticmethod
    def _clean(text: str) -> str:
        text = str(text or "").strip()
        text = re.sub(r"^```[a-zA-Z]*\s*", "", text)
        text = re.sub(r"\s*```$", "", text).strip()
        text = re.sub(r"^(summary|feedback)\s*:\s*", "", text, flags=re.IGNORECASE)
        text = re.sub(r"\s+", " ", text).strip()
        if len(text) > MAX_SUMMARY_CHARS:
            text = text[:MAX_SUMMARY_CHARS].rsplit(" ", 1)[0].rstrip() + "..."
        return text
