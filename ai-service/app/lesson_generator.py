"""
W3Schools-style lesson generator.

Writes a short, structured tutorial for a topic - an introduction, a handful of
sections, a worked example and a summary - using Gemini when an API key is
configured, and falling back to deterministic templates so the "Website" lesson
still opens with useful content when the model is unavailable.

The output is a JSON-safe dict shaped for the My Subjects panel:

    {
      "title":    "...",
      "summary":  "...",
      "sections": [{"heading", "body", "code", "note"}, ...],
      "provider": "gemini" | "openai" | "template",
      "available": true
    }

`code` and `note` are always present (possibly empty) so the frontend can render
a section without checking for missing keys.
"""

import json
import logging
import os
import re

logger = logging.getLogger("lesson_generator")

DIFFICULTIES = ("BEGINNER", "INTERMEDIATE", "ADVANCED")

# A lesson is short on purpose: a few sections read in one sitting, the way a
# single W3Schools chapter is. Anything longer stops being skimmable.
MAX_SECTIONS = 8

SYSTEM_PROMPT = (
    "You are a friendly instructor who writes short, beginner-friendly tutorials "
    "in the style of W3Schools. Use simple language and short sentences. Explain "
    "one idea at a time and always ground the explanation in a small, concrete "
    "example. Return ONLY a JSON object with exactly these keys: "
    '"title" (string), "summary" (one or two sentences), and "sections" (an array '
    "of 4 to 6 objects). Every section object must have exactly these keys: "
    '"heading" (string), "body" (2 to 4 short sentences of plain text), '
    '"code" (a short example snippet, or an empty string when no code applies), '
    'and "note" (a short tip or warning, or an empty string). '
    "Do not use markdown, do not wrap the JSON in code fences, and do not add "
    "any keys beyond those listed."
)


def _clean(value, limit: int) -> str:
    return re.sub(r"\s+", " ", str(value or "").strip())[:limit].strip()


class LessonGeneratorService:
    """Generates a W3Schools-style lesson via Gemini/OpenAI, or templates."""

    def __init__(self):
        self.provider = os.environ.get("LESSON_PROVIDER",
                                       os.environ.get("QUESTION_PROVIDER", "gemini")).lower()
        self.gemini_key = os.environ.get("GEMINI_API_KEY", "")
        self.openai_key = os.environ.get("OPENAI_API_KEY", "")
        self.model = os.environ.get("LESSON_MODEL",
                                    os.environ.get("QUESTION_MODEL", "gemini-1.5-flash"))
        self.openai_model = os.environ.get("LESSON_OPENAI_MODEL",
                                           os.environ.get("OPENAI_MODEL", "gpt-4o-mini"))

    # ------------------------------------------------------------------ #
    def _has_real_key(self, key: str) -> bool:
        return bool(key) and "your-" not in key and "here" not in key

    def generate(self, topic: str, subject: str = "", difficulty: str = "BEGINNER",
                 description: str = "", provider: str = None) -> dict:
        topic = (topic or "this topic").strip()
        subject = (subject or "").strip()
        description = _clean(description, 500)
        difficulty = (difficulty or "BEGINNER").upper()
        if difficulty not in DIFFICULTIES:
            difficulty = "BEGINNER"
        provider = (provider or self.provider).lower()

        lesson = None
        used_provider = "template"
        if provider in ("gemini", "openai") and self._has_real_key(
                self.gemini_key if provider == "gemini" else self.openai_key):
            try:
                lesson = self._gemini(topic, subject, difficulty, description) \
                    if provider == "gemini" \
                    else self._openai(topic, subject, difficulty, description)
                if lesson:
                    used_provider = provider
            except Exception as exc:
                logger.warning("Lesson generation via %s failed: %s", provider, exc)

        if not lesson:
            lesson = self._fallback(topic, subject, difficulty, description)

        lesson["provider"] = used_provider
        lesson["available"] = True
        lesson["topic"] = topic
        lesson["difficulty"] = difficulty
        return lesson

    # ------------------------------------------------------------------ #
    def _prompt(self, topic: str, subject: str, difficulty: str, description: str) -> str:
        focus = f"Subject: {subject}\n" if subject else ""
        focus += f"Topic: {topic}\n"
        if description:
            focus += f"Topic description: {description}\n"
        focus += (f"Audience difficulty: {difficulty}\n"
                  f"Write the tutorial for the topic \"{topic}\" only, in the style "
                  f"of W3Schools. Keep it to the basics a student meeting \"{topic}\" "
                  "for the first time would need.")
        return focus

    def _gemini(self, topic: str, subject: str, difficulty: str, description: str) -> dict:
        from google import genai
        client = genai.Client(api_key=self.gemini_key)
        response = client.models.generate_content(
            model=self.model,
            contents=f"{SYSTEM_PROMPT}\n\n{self._prompt(topic, subject, difficulty, description)}",
            config={"response_mime_type": "application/json"},
        )
        return self._parse(response.text)

    def _openai(self, topic: str, subject: str, difficulty: str, description: str) -> dict:
        from openai import OpenAI
        client = OpenAI(api_key=self.openai_key)
        response = client.chat.completions.create(
            model=self.openai_model,
            messages=[
                {"role": "system", "content": SYSTEM_PROMPT},
                {"role": "user", "content": self._prompt(topic, subject, difficulty, description)},
            ],
            temperature=0.6,
            max_tokens=2000,
            response_format={"type": "json_object"},
        )
        return self._parse(response.choices[0].message.content)

    # ------------------------------------------------------------------ #
    def _parse(self, raw: str) -> dict:
        """Turn whatever the model returned into a clean lesson, or None."""
        if not raw:
            return None
        text = raw.strip()
        if text.startswith("```"):
            text = re.sub(r"^```[a-zA-Z]*\s*", "", text)
            text = re.sub(r"```$", "", text).strip()
        try:
            data = json.loads(text)
        except json.JSONDecodeError:
            match = re.search(r"\{.*\}", text, re.S)
            if not match:
                logger.warning("Could not parse generated lesson as JSON")
                return None
            try:
                data = json.loads(match.group(0))
            except json.JSONDecodeError:
                return None
        if not isinstance(data, dict):
            return None

        title = _clean(data.get("title"), 200)
        summary = _clean(data.get("summary"), 600)
        sections = []
        for row in (data.get("sections") or [])[:MAX_SECTIONS]:
            if not isinstance(row, dict):
                continue
            heading = _clean(row.get("heading"), 200)
            body = _clean(row.get("body"), 2000)
            if not heading or not body:
                continue
            sections.append({
                "heading": heading,
                "body": body,
                "code": str(row.get("code") or "").strip()[:2000],
                "note": _clean(row.get("note"), 400),
            })
        if not sections:
            return None
        return {"title": title or "Lesson", "summary": summary, "sections": sections}

    # ------------------------------------------------------------------ #
    def _fallback(self, topic: str, subject: str, difficulty: str,
                  description: str) -> dict:
        """A deterministic tutorial so the lesson still works with no API key."""
        subject = subject or "this subject"
        described = f" {description}" if description else ""
        level = {
            "BEGINNER": "If you are new to it, take it one step at a time.",
            "INTERMEDIATE": "You should already know the basics; focus on how the pieces fit together.",
            "ADVANCED": "Expect to reason about edge cases and trade-offs.",
        }.get(difficulty, "Take it one step at a time.")

        sections = [
            {
                "heading": f"What is {topic}?",
                "body": (f"{topic} is a core idea in {subject}.{described} "
                         "In simple terms, it is the part of the subject that deals "
                         f"with {topic.lower()} and how it is applied in practice."),
                "code": "",
                "note": "",
            },
            {
                "heading": f"Why does {topic} matter?",
                "body": (f"Later topics in {subject} build on {topic}, so getting "
                         "comfortable with it now makes everything that follows easier. "
                         "It also comes up in exams and in real problems."),
                "code": "",
                "note": "",
            },
            {
                "heading": "Key points to remember",
                "body": (f"Learn the definition of {topic} first, then the steps or "
                         "rules that make it work. Keep the purpose in mind: knowing "
                         "why a step is taken is what lets you apply it to a new problem "
                         "instead of repeating an example."),
                "code": "",
                "note": level,
            },
            {
                "heading": "A simple example",
                "body": (f"Start with the smallest example of {topic} you can find. "
                         "Work through it slowly, then change one thing and predict what "
                         "happens. Comparing the two runs is the fastest way to see how "
                         f"{topic} behaves."),
                "code": "",
                "note": "Try the practice questions below to check your understanding.",
            },
            {
                "heading": "Common mistakes",
                "body": (f"The most common mistakes are skipping the basics of {topic} "
                         "to get to the interesting parts, and memorising steps without "
                         "understanding why they are needed. Slow down on the definition "
                         "and the first example before moving on."),
                "code": "",
                "note": "",
            },
            {
                "heading": "Summary",
                "body": (f"{topic} is a foundational part of {subject}. Know what it is, "
                         "why it matters and how to apply it to a simple example, then "
                         "practise until the steps feel natural."),
                "code": "",
                "note": "",
            },
        ]

        return {
            "title": f"{topic} - Tutorial",
            "summary": f"A short, beginner-friendly introduction to {topic} in {subject}.",
            "sections": sections,
        }
