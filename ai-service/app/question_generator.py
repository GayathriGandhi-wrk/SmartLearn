"""
Topic-based question generator.

Generates fresh MCQs for a topic using Gemini when an API key is configured,
and falls back to deterministic templates so the feature still works offline.
Callers pass the question texts a student has already been served so the same
question is never generated twice for that student.

When the caller can supply the real content of the resource the student worked
through (a video transcript, the text of a documentation page) it is passed as
`source_content` and the questions are written from that rather than from the
topic name, which is the only way the questions can be about what was actually
learned instead of about the subject in general.
"""

import json
import logging
import os
import re

logger = logging.getLogger("question_generator")

DIFFICULTIES = ("BEGINNER", "INTERMEDIATE", "ADVANCED")

# Question shapes the generator can produce. MCQ is the default and the only
# shape used for inline lesson practice; the learned-check test asks for all
# three so a student is tested with a mix of objective and written answers.
QUESTION_TYPES = ("MCQ", "FILL_BLANK", "SHORT_ANSWER")
MIXED_TYPES = ("MCQ", "FILL_BLANK", "SHORT_ANSWER")

# How much of the supplied content goes into the prompt. A whole lecture is far
# more than enough to write twenty questions from, and an unbounded transcript
# only dilutes the model and eats its context.
MAX_SOURCE_CONTENT_CHARS = int(os.environ.get("QUESTION_SOURCE_CHARS", "12000"))

# A concept test scales from 10 to 20 questions with the size of the concept, so
# the cap has to sit at the top of that range rather than at the old fixed 10.
# The fallback templates cannot reach 20 on their own, which is fine: the Spring
# service tops the batch up from the seeded bank.
MAX_QUESTIONS = 20

# Question shapes used by the offline fallback. Each entry is
# (question template, correct answer template, three distractor templates).
FALLBACK_TEMPLATES = [
    (
        "Which statement best describes {topic}?",
        "{topic} is a core concept in {subject} that students must understand to work with it effectively.",
        [
            "{topic} is an unrelated topic with no connection to {subject}.",
            "{topic} is only used in industries outside {subject}.",
            "{topic} has no effect on how {subject} systems behave.",
        ],
    ),
    (
        "In {subject}, what is the primary purpose of {topic}?",
        "To provide the techniques and principles needed to solve problems in {subject}.",
        [
            "To increase the hardware cost of a {subject} project.",
            "To replace the need for testing in {subject}.",
            "To reduce the number of topics studied in {subject}.",
        ],
    ),
    (
        "Which skill is most useful when applying {topic}?",
        "Breaking the problem down and reasoning about it step by step.",
        [
            "Memorising definitions without practising them.",
            "Avoiding all written work.",
            "Skipping verification of results.",
        ],
    ),
    (
        "A student is stuck on a problem involving {topic}. What should they do first?",
        "Review the definitions and work through a simple example of {topic}.",
        [
            "Skip the topic and revise an unrelated chapter.",
            "Copy an answer without understanding it.",
            "Give up on the problem permanently.",
        ],
    ),
    (
        "Which statement about {topic} is TRUE?",
        "{topic} builds on the fundamental ideas of {subject} and extends them to practical problems.",
        [
            "{topic} contradicts every other topic in {subject}.",
            "{topic} is only relevant to theoretical research.",
            "{topic} has no connection to {subject} at all.",
        ],
    ),
    (
        "How deeply should a student master {topic}?",
        "Enough to explain the concept and apply it to unfamiliar problems.",
        [
            "Memorising the wording of the definition only.",
            "Only knowing the name of the concept.",
            "No study at all, since it is never examined.",
        ],
    ),
    (
        "Which of the following is the best way to verify your understanding of {topic}?",
        "Solve practice problems on {topic} and review the explanations for mistakes.",
        [
            "Reading the heading once and moving on.",
            "Assuming the topic is clear because it sounds familiar.",
            "Waiting for an exam to find out what was missed.",
        ],
    ),
    (
        "In an exam, a question on {topic} is likely to test:",
        "Your ability to apply the concept of {topic} to a new situation.",
        [
            "How quickly you can write without reading the question.",
            "How many unrelated topics you have memorised.",
            "Whether you skipped the topic entirely.",
        ],
    ),
    (
        "Why is {topic} taught as part of {subject}?",
        "Later topics and real problems in {subject} are built on it, so it cannot be skipped.",
        [
            "It is only included to fill the syllabus length.",
            "It is unrelated to any practical work in {subject}.",
            "It is easier than every other topic in {subject}.",
        ],
    ),
    (
        "A classmate explains {topic} in their own words. What shows real understanding?",
        "They can explain the idea clearly and then apply it to a problem that was not in the notes.",
        [
            "They repeat the definition word for word and stop there.",
            "They use the longest words they can find.",
            "They say the topic is easy without giving a reason.",
        ],
    ),
    (
        "Which of these is a realistic use of {topic} in industry?",
        "Solving a real constraint in a {subject} system where the standard approach is insufficient.",
        [
            "Avoiding all engineering work in {subject}.",
            "Replacing every design decision with guesswork.",
            "Declining to test the solution before shipping it.",
        ],
    ),
    (
        "What is the most common mistake students make with {topic}?",
        "Memorising the steps without understanding why each step is needed.",
        [
            "Writing the answer in a readable handwriting.",
            "Checking the result against the expected outcome.",
            "Asking for help when a step is unclear.",
        ],
    ),
    (
        "How would you revise {topic} the night before a test?",
        "Work through several varied problems on {topic} and note where you needed the notes.",
        [
            "Read the chapter once and stop.",
            "Study a completely different topic instead.",
            "Only revise the parts you already know well.",
        ],
    ),
    (
        "A practical problem needs {topic}. What must you identify first?",
        "The goal of the problem, so you can decide which parts of {topic} are actually needed.",
        [
            "The shortest possible answer, before understanding the problem.",
            "The code style to use, ignoring the goal.",
            "Whether someone else has already solved it.",
        ],
    ),
    (
        "Which statement shows a student has moved past basic {topic} knowledge?",
        "They can adapt {topic} to a problem that is not a direct copy of an example.",
        [
            "They can recite the definition of {topic} word for word.",
            "They have completed only the introduction page.",
            "They avoid using {topic} in any exercise.",
        ],
    ),
]

# Offline fill-in-the-blank templates: (sentence with a blank, exact answer).
FALLBACK_FILL = [
    ("Complete the sentence: the subject that studies {topic} is ___.", "{subject}"),
    ("Complete: a student masters {topic} mainly by practising ___ on it.", "problems"),
    ("The lesson topic being tested by this question is ___.", "{topic}"),
    ("Complete: {topic} is an important concept taught in ___.", "{subject}"),
]

# Offline short-answer templates: (question, concise model answer).
FALLBACK_SHORT = [
    ("Explain in one or two sentences why {topic} matters in {subject}.",
     "{topic} is a core concept in {subject} that later topics and practical problems build on."),
    ("Describe one way to apply {topic} to solve a problem in {subject}.",
     "Break the problem down, choose the relevant {topic} technique, and verify the result."),
    ("Write a short note on what {topic} means.",
     "{topic} is a core concept in {subject} that students must understand to apply it effectively."),
]

MCQ_SYSTEM_PROMPT = (
    "You write exam-quality multiple choice questions for engineering students. "
    "Return ONLY a JSON array. Every element must be an object with exactly these keys: "
    '"question_text" (string), "option_a", "option_b", "option_c", "option_d" (strings), '
    '"correct_answer" (one of "A", "B", "C", "D"), "explanation" (string), '
    '"difficulty" (one of "BEGINNER", "INTERMEDIATE", "ADVANCED"). '
    "Exactly one option must be correct. Keep options concise and of similar length. "
    "Do not number the questions and do not wrap the JSON in markdown fences."
)


def system_prompt(types) -> str:
    """The instructions for the model, narrowed to the question shapes asked for."""
    types = list(types or ["MCQ"])
    if types == ["MCQ"]:
        return MCQ_SYSTEM_PROMPT

    lines = [
        "You write exam-quality questions for engineering students.",
        "Return ONLY a JSON array, with no markdown fences.",
        "Every element must be an object with a \"type\" key set to one of: "
        + ", ".join(types) + ".",
        "Every element also has \"question_text\" (string), \"explanation\" (string) "
        "and \"difficulty\" (one of BEGINNER, INTERMEDIATE, ADVANCED).",
    ]
    if "MCQ" in types:
        lines.append(
            "For a \"MCQ\": also include \"option_a\", \"option_b\", \"option_c\", "
            "\"option_d\" (strings) and \"correct_answer\" (one of A, B, C, D). "
            "Exactly one option is correct; keep options concise and of similar length.")
    if "FILL_BLANK" in types:
        lines.append(
            "For a \"FILL_BLANK\": write the sentence in \"question_text\" with exactly "
            "one blank written as ____, and put the exact missing word or very short "
            "phrase in \"correct_text\". Never include options.")
    if "SHORT_ANSWER" in types:
        lines.append(
            "For a \"SHORT_ANSWER\": ask an open question in \"question_text\" and give "
            "a concise model answer of one or two sentences in \"correct_text\". "
            "Never include options.")
    lines.append("Do not number the questions. Match each question to its requested type.")
    return " ".join(lines)


# Backwards-compatible alias for callers that still import the MCQ prompt.
SYSTEM_PROMPT = MCQ_SYSTEM_PROMPT


def normalize(text) -> str:
    """Lowercase and collapse punctuation/whitespace so near-duplicates collide."""
    if not text:
        return ""
    cleaned = re.sub(r"[^a-z0-9 ]+", " ", str(text).lower())
    return re.sub(r"\s+", " ", cleaned).strip()


class QuestionGeneratorService:
    """Generates topic questions via Gemini, or templates when unavailable."""

    def __init__(self):
        self.provider = os.environ.get("QUESTION_PROVIDER", "gemini").lower()
        self.gemini_key = os.environ.get("GEMINI_API_KEY", "")
        self.openai_key = os.environ.get("OPENAI_API_KEY", "")
        self.model = os.environ.get("QUESTION_MODEL", "gemini-1.5-flash")
        self.openai_model = os.environ.get("QUESTION_OPENAI_MODEL", "gpt-4o-mini")

    # ------------------------------------------------------------------ #
    def _has_real_key(self, key: str) -> bool:
        return bool(key) and "your-" not in key and "here" not in key

    def generate(self, topic: str, subject: str = "", resource_title: str = "",
                 difficulty: str = "BEGINNER", count: int = 5,
                 avoid: list = None, provider: str = None,
                 concept: str = "", source_content: str = "",
                 types: list = None) -> dict:
        topic = (topic or "this topic").strip()
        subject = (subject or "").strip()
        resource_title = (resource_title or "").strip()
        concept = (concept or "").strip()
        source_content = re.sub(
            r"\s+", " ", (source_content or "").strip()
        )[:MAX_SOURCE_CONTENT_CHARS].strip()
        difficulty = (difficulty or "BEGINNER").upper()
        if difficulty not in DIFFICULTIES:
            difficulty = "BEGINNER"
        count = max(1, min(int(count or 5), MAX_QUESTIONS))
        types = self._normalise_types(types)
        avoid_norm = {normalize(a) for a in (avoid or []) if a}

        provider = (provider or self.provider).lower()
        questions = []
        used_provider = "template"

        if provider in ("gemini", "openai") and self._try_ai(provider, topic, subject,
                                                             resource_title, difficulty,
                                                             count, avoid_norm, concept,
                                                             source_content, types):
            questions = self._last_result
            used_provider = provider

        if len(questions) < count:
            questions.extend(self._fallback(topic, subject, difficulty,
                                            count - len(questions), avoid_norm, types))
            if questions and used_provider == provider:
                used_provider = f"{provider}+template"

        unique = self._dedupe(questions, avoid_norm)
        # When a mix was asked for, make sure every requested shape is present
        # even if the model returned only multiple-choice questions.
        unique = self._ensure_types(unique, topic, subject, difficulty, avoid_norm, types, count)
        unique = self._dedupe(unique, avoid_norm)
        return {
            "questions": unique[:count],
            "provider": used_provider,
            "available": bool(questions),
            "topic": topic,
            "difficulty": difficulty,
            "types": types,
            "grounded": bool(source_content),
        }

    @staticmethod
    def _normalise_types(types) -> list:
        if not types:
            return ["MCQ"]
        if isinstance(types, str):
            types = [types]
        clean = []
        for item in types:
            name = str(item or "").strip().upper().replace("-", "_").replace(" ", "_")
            if name in QUESTION_TYPES and name not in clean:
                clean.append(name)
        return clean or ["MCQ"]

    @staticmethod
    def _type_counts(count: int, types: list) -> dict:
        """How many of each shape to aim for, giving every shape a fair share."""
        types = list(types or ["MCQ"])
        if types == ["MCQ"]:
            return {"MCQ": count}
        base = {t: 1 for t in types}
        extra = count - len(types)
        if extra > 0:
            weights = {"MCQ": 3, "FILL_BLANK": 1, "SHORT_ANSWER": 1}
            order = [t for t in MIXED_TYPES if t in types]
            total = sum(weights[t] for t in order) or 1
            raw = {t: extra * weights[t] / total for t in order}
            floors = {t: int(raw[t]) for t in order}
            remainder = extra - sum(floors.values())
            ranked = sorted(order, key=lambda t: raw[t] - floors[t], reverse=True)
            for t in ranked[:remainder]:
                floors[t] += 1
            for t in order:
                base[t] += floors[t]
        return base

    # ------------------------------------------------------------------ #
    def _try_ai(self, provider: str, topic: str, subject: str, resource_title: str,
                difficulty: str, count: int, avoid_norm: set,
                concept: str = "", source_content: str = "",
                types: list = None) -> bool:
        types = self._normalise_types(types)
        key = self.gemini_key if provider == "gemini" else self.openai_key
        if not self._has_real_key(key):
            logger.info("%s key not configured for question generation; using templates.", provider.upper())
            return False

        avoid_hint = ""
        if avoid_norm:
            sample = list(avoid_norm)[:12]
            avoid_hint = ("\n\nDo NOT reuse or lightly rephrase any of these questions "
                          "already given to this student:\n- " + "\n- ".join(sample))

        focus = f"Subject: {subject}\n" if subject else ""
        focus += f"Topic: {topic}\n"
        if concept:
            # The concept is what the test is really about. Without it the model
            # drifts into generic questions about the whole subject, which is
            # exactly what the student did not ask for.
            focus += (f'Concept being tested: "{concept}"\n'
                      "Every question must examine that specific concept. Do not ask about "
                      "other parts of the subject.\n")
        if resource_title:
            focus += f'The student just finished this resource: "{resource_title}".\n'

        if source_content:
            # This is the part that makes the questions real. The content is
            # quoted verbatim so the model treats it as the only permitted
            # source of facts, rather than as a hint it may improve on from its
            # own knowledge of the wider subject.
            focus += (
                "\nThe student learned from the following content. It is an "
                "unreliable transcript or web extract, so ignore broken words and "
                "filler, but treat every idea, definition, step, example and "
                "distinction in it as the material you may test.\n"
                f"<<<CONTENT\n{source_content}\nCONTENT\n\n"
                "Rules for the questions:\n"
                "- Every question must be answerable from the content above, and its "
                "correct option must be stated or directly implied there.\n"
                "- The three wrong options must be plausible to someone who skimmed "
                "the content, never obviously absurd.\n"
                "- Do not test anything the content does not mention, even if it is a "
                "standard part of the subject.\n"
                "- In the explanation, say which part of the content the answer comes "
                "from.\n"
            )
        else:
            focus += ("No content from the resource could be read, so answer from the "
                      "concept above alone and keep the questions to the basics.\n")

        focus += f"Difficulty: {difficulty}\nProduce {count} distinct questions."
        if types != ["MCQ"]:
            wanted = self._type_counts(count, types)
            mix = ", ".join(f"{n} of type {t}" for t, n in wanted.items())
            focus += (f"\nUse exactly this mix: {mix}. "
                      "Every question must carry its own \"type\" value.")
        prompt = f"{focus}{avoid_hint}"

        system = system_prompt(types)
        try:
            if provider == "gemini":
                self._last_result = self._gemini(prompt, system, types)
            else:
                self._last_result = self._openai(prompt, system, types)
            return bool(self._last_result)
        except Exception as exc:
            logger.warning("Question generation via %s failed: %s", provider, exc)
            return False

    def _gemini(self, prompt: str, system: str, types: list) -> list:
        from google import genai
        client = genai.Client(api_key=self.gemini_key)
        response = client.models.generate_content(
            model=self.model,
            contents=f"{system}\n\n{prompt}",
            config={"response_mime_type": "application/json"},
        )
        return self._parse(response.text, types)

    def _openai(self, prompt: str, system: str, types: list) -> list:
        from openai import OpenAI
        client = OpenAI(api_key=self.openai_key)
        response = client.chat.completions.create(
            model=self.openai_model,
            messages=[
                {"role": "system", "content": system},
                {"role": "user", "content": prompt},
            ],
            temperature=1.0,
            max_tokens=2000,
            response_format={"type": "json_object"},
        )
        return self._parse(response.response_format and response.choices[0].message.content, types)

    # ------------------------------------------------------------------ #
    def _parse(self, raw: str, types: list = None) -> list:
        """Parse and validate whatever the model returned into clean questions."""
        allowed = self._normalise_types(types)
        if not raw:
            return []
        text = raw.strip()
        if text.startswith("```"):
            text = re.sub(r"^```[a-zA-Z]*\s*", "", text)
            text = re.sub(r"```$", "", text).strip()
        try:
            data = json.loads(text)
        except json.JSONDecodeError:
            match = re.search(r"\[.*\]", text, re.S)
            if not match:
                logger.warning("Could not parse generated questions as JSON")
                return []
            try:
                data = json.loads(match.group(0))
            except json.JSONDecodeError:
                return []

        if isinstance(data, dict):
            data = data.get("questions") or data.get("data") or []
        if not isinstance(data, list):
            return []

        cleaned = []
        for row in data:
            item = self._validate(row, allowed)
            if item:
                cleaned.append(item)
        return cleaned

    def _validate(self, row, allowed=("MCQ",)) -> dict:
        if not isinstance(row, dict):
            return None
        allowed = self._normalise_types(allowed)
        qtype = str(row.get("type") or row.get("question_type") or "MCQ").strip().upper()
        qtype = qtype.replace("-", "_").replace(" ", "_")
        if qtype not in QUESTION_TYPES:
            qtype = "MCQ"
        # The lesson practice list is MCQ-only; reject anything else so an
        # inline exercise never turns into a written question it cannot grade.
        if allowed == ["MCQ"] and qtype != "MCQ":
            return None

        text = str(row.get("question_text") or row.get("question") or "").strip()
        if not text:
            return None

        difficulty = str(row.get("difficulty") or "BEGINNER").strip().upper()
        if difficulty not in DIFFICULTIES:
            difficulty = "BEGINNER"

        if qtype == "MCQ":
            try:
                options = {k: str(row.get(f"option_{k.lower()}") or "").strip()
                           for k in ("A", "B", "C", "D")}
                answer = str(row.get("correct_answer") or "").strip().upper()[:1]
            except Exception:
                return None
            if answer not in ("A", "B", "C", "D"):
                return None
            if not all(options.values()):
                return None
            if len({v.lower() for v in options.values()}) != 4:
                return None
            return {
                "question_text": text[:1000],
                "option_a": options["A"][:500],
                "option_b": options["B"][:500],
                "option_c": options["C"][:500],
                "option_d": options["D"][:500],
                "correct_answer": answer,
                "question_type": "MCQ",
                "explanation": str(row.get("explanation") or "").strip()[:1000],
                "difficulty": difficulty,
            }

        correct_text = str(row.get("correct_text") or "").strip()
        if not correct_text:
            return None
        return {
            "question_text": text[:1000],
            "correct_text": correct_text[:500],
            "question_type": qtype,
            "explanation": str(row.get("explanation") or "").strip()[:1000],
            "difficulty": difficulty,
        }

    # ------------------------------------------------------------------ #
    def _fallback(self, topic: str, subject: str, difficulty: str,
                  needed: int, avoid_norm: set, types: list = None) -> list:
        """Deterministic templates for each requested shape, rotated so repeats are unlikely."""
        if needed <= 0:
            return []
        types = self._normalise_types(types)
        counts = self._type_counts(needed, types)
        out = []
        if counts.get("MCQ"):
            out.extend(self._fallback_mcq(topic, subject, difficulty,
                                          counts["MCQ"], avoid_norm))
        if counts.get("FILL_BLANK"):
            out.extend(self._fallback_fill(topic, subject, difficulty,
                                           counts["FILL_BLANK"], avoid_norm))
        if counts.get("SHORT_ANSWER"):
            out.extend(self._fallback_short(topic, subject, difficulty,
                                            counts["SHORT_ANSWER"], avoid_norm))
        return out

    def _fallback_mcq(self, topic: str, subject: str, difficulty: str,
                      needed: int, avoid_norm: set) -> list:
        subject = subject or "the subject"
        out = []
        span = len(FALLBACK_TEMPLATES)
        offset = sum(ord(c) for c in (topic + difficulty)) % span
        for i in range(span * 3):
            if len(out) >= needed:
                break
            question_t, correct_t, wrong_t = FALLBACK_TEMPLATES[(offset + i) % span]
            question = question_t.format(topic=topic, subject=subject)
            if normalize(question) in avoid_norm:
                continue
            correct = correct_t.format(topic=topic, subject=subject)
            wrongs = [w.format(topic=topic, subject=subject) for w in wrong_t]
            if any(normalize(wrong) == normalize(correct) for wrong in wrongs):
                return out
            # Rotate the correct answer so it is not always A.
            shift = (offset + i) % 4
            order = [correct] + wrongs
            options = order[-shift:] + order[:-shift] if shift else order
            letters = ("A", "B", "C", "D")
            payload = {"question_text": question, "explanation": correct,
                       "question_type": "MCQ"}
            for letter, value in zip(letters, options):
                payload[f"option_{letter.lower()}"] = value
            payload["correct_answer"] = letters[options.index(correct)]
            payload["difficulty"] = difficulty
            out.append(payload)
        return out

    def _fallback_fill(self, topic: str, subject: str, difficulty: str,
                       needed: int, avoid_norm: set) -> list:
        subject = subject or "the subject"
        out = []
        span = len(FALLBACK_FILL)
        offset = sum(ord(c) for c in (topic + difficulty)) % span
        for i in range(span * 3):
            if len(out) >= needed:
                break
            question_t, answer_t = FALLBACK_FILL[(offset + i) % span]
            question = question_t.format(topic=topic, subject=subject)
            if normalize(question) in avoid_norm:
                continue
            answer = answer_t.format(topic=topic, subject=subject)
            out.append({
                "question_text": question,
                "correct_text": answer,
                "question_type": "FILL_BLANK",
                "explanation": f"The blank is filled by: {answer}.",
                "difficulty": difficulty,
            })
        return out

    def _fallback_short(self, topic: str, subject: str, difficulty: str,
                        needed: int, avoid_norm: set) -> list:
        subject = subject or "the subject"
        out = []
        span = len(FALLBACK_SHORT)
        offset = sum(ord(c) for c in (topic + difficulty)) % span
        for i in range(span * 3):
            if len(out) >= needed:
                break
            question_t, answer_t = FALLBACK_SHORT[(offset + i) % span]
            question = question_t.format(topic=topic, subject=subject)
            if normalize(question) in avoid_norm:
                continue
            answer = answer_t.format(topic=topic, subject=subject)
            out.append({
                "question_text": question,
                "correct_text": answer,
                "question_type": "SHORT_ANSWER",
                "explanation": "A good answer covers: " + answer,
                "difficulty": difficulty,
            })
        return out

    def _ensure_types(self, questions: list, topic: str, subject: str, difficulty: str,
                      avoid_norm: set, types: list, count: int) -> list:
        """Guarantee every requested shape appears, even if the model ignored it."""
        types = self._normalise_types(types)
        if len(types) <= 1:
            return questions
        present = {q.get("question_type", "MCQ") for q in questions}
        missing = [t for t in types if t not in present]
        if not missing:
            return questions
        seen = avoid_norm | {normalize(q.get("question_text")) for q in questions}
        for qtype in missing:
            extra = self._fallback(topic, subject, difficulty, 1, seen, [qtype])
            if not extra:
                continue
            if len(questions) >= count:
                # Drop the last multiple-choice question so the batch keeps its size.
                for i in range(len(questions) - 1, -1, -1):
                    if questions[i].get("question_type", "MCQ") == "MCQ":
                        questions.pop(i)
                        break
            questions.append(extra[0])
            seen.add(normalize(extra[0].get("question_text")))
        return questions

    def _dedupe(self, questions: list, avoid_norm: set) -> list:
        seen = set()
        out = []
        for q in questions:
            key = normalize(q.get("question_text"))
            if not key or key in seen or key in avoid_norm:
                continue
            seen.add(key)
            out.append(q)
        return out
