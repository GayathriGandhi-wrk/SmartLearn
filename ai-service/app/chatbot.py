"""
AI Chatbot service.

Uses Gemini or OpenAI when a working API key is configured. When no provider is
available (or the provider fails), a topic-aware rule engine answers from the
same subject/topic catalogue the rest of the system uses, so a student still
gets an answer about the concept they asked about instead of a fixed message.
"""

import importlib.util
import json
import logging
import os
import re
import time
from pathlib import Path

logger = logging.getLogger("chatbot")

# Short, high-quality explanations for the concepts students ask about most.
# The catalogue below covers the rest of the syllabus.
CONCEPT_ANSWERS = {
    "binary search": ("Binary search is an O(log n) algorithm that repeatedly divides "
                      "a sorted array in half, comparing the target with the middle element "
                      "to decide which half to search next."),
    "linear search": "Linear search checks each element in order until it finds the target, so it runs in O(n) time and works on unsorted data.",
    "normalization": ("Normalization organizes database tables to reduce redundancy and "
                      "dependency by dividing tables and defining relationships (1NF, 2NF, 3NF, BCNF)."),
    "linked list": ("A linked list stores elements in nodes, each pointing to the next node. "
                     "It supports O(1) insertion at a known position but O(n) indexed access."),
    "stack": "A stack is a LIFO data structure supporting push, pop and peek in O(1) time.",
    "queue": "A queue is a FIFO data structure with enqueue at the rear and dequeue at the front.",
    "tree": "A tree is a hierarchical structure of nodes with a root and children. A binary tree has at most two children per node.",
    "graph": "A graph is a set of vertices connected by edges. It is used to model networks, paths and relationships.",
    "hashing": "Hashing maps a key to a bucket index with a hash function. It gives fast average O(1) lookup, with collision handling such as chaining or open addressing.",
    "sorting": "Sorting arranges data in order. Common choices are quicksort (usually fastest), mergesort (stable, O(n log n)) and insertion sort (good for small or nearly sorted data).",
    "quicksort": "Quicksort picks a pivot, partitions smaller and larger elements around it, then sorts the partitions recursively. It averages O(n log n) time and sorts in place.",
    "merge sort": "Merge sort splits the list in half, sorts each half and merges them. It is stable and always O(n log n), but uses O(n) extra memory.",
    "bubble sort": "Bubble sort repeatedly swaps adjacent elements that are out of order. It is easy to learn but O(n^2), so it is only suitable for small inputs.",
    "big o": "Big-O notation describes how an algorithm's time or space grows with input size, e.g. O(1) constant, O(log n) logarithmic, O(n) linear, O(n^2) quadratic.",
    "time complexity": "Time complexity measures how running time grows with input size. Count the dominant operation and express it in Big-O notation.",
    "space complexity": "Space complexity measures how much memory an algorithm needs as input grows, including auxiliary space.",
    "recursion": "Recursion solves a problem by calling the same function on a smaller version of it. Every recursive function needs a base case and a step that moves toward it.",
    "dynamic programming": ("Dynamic programming solves problems by breaking them into "
                             "overlapping subproblems and storing results to avoid recomputation."),
    "greedy": "A greedy algorithm makes the locally best choice at each step. It is simple and fast, but only correct when the problem has the greedy-choice property.",
    "dijkstra": ("Dijkstra's algorithm finds shortest paths from a source node to all others "
                  "in a weighted graph with non-negative edges, running in O((V+E) log V) with a heap."),
    "operating system": ("An operating system manages hardware and software resources, "
                          "handling processes, memory, files and I/O."),
    "process": "A process is a program in execution with its own address space and PCB. A thread is a lighter unit of execution that shares the process memory.",
    "deadlock": "Deadlock happens when processes each hold a resource the other needs and none can proceed. The four conditions are mutual exclusion, hold-and-wait, no preemption and circular wait.",
    "virtual memory": "Virtual memory gives each process its own address space and maps pages to physical RAM, using a page table and demand paging.",
    "jvm": ("The JVM executes Java bytecode, managing memory, garbage collection and "
             "platform independence."),
    "oop": "Object-oriented programming organizes code around objects that combine state and behaviour. Its pillars are encapsulation, inheritance, polymorphism and abstraction.",
    "inheritance": "Inheritance lets a child class reuse and extend the fields and methods of a parent class.",
    "polymorphism": "Polymorphism lets one interface have different implementations, for example through method overriding or overloading.",
    "encapsulation": "Encapsulation hides internal data behind methods, so the object controls how its state is read and changed.",
    "abstraction": "Abstraction exposes only the essential features of something and hides the implementation details.",
    "pointer": "A pointer stores a memory address. It allows direct memory access and dynamic data structures, but must be handled carefully to avoid invalid access.",
    "sql join": "A JOIN combines rows from two tables using a related column. INNER returns matches, LEFT keeps all left rows, RIGHT keeps all right rows, and FULL keeps both.",
    "primary key": "A primary key uniquely identifies each row in a table and cannot be null.",
    "foreign key": "A foreign key is a column that refers to the primary key of another table, enforcing a relationship between them.",
    "acid": "ACID is the set of properties that make database transactions reliable: Atomicity, Consistency, Isolation and Durability.",
    "cap theorem": "The CAP theorem says a distributed data store can guarantee at most two of Consistency, Availability and Partition tolerance at the same time.",
    "index": "A database index is a data structure that speeds up lookups on indexed columns, at the cost of extra storage and slower writes.",
    "tcp": "TCP is a connection-oriented transport protocol. It guarantees delivery, order and error checking, unlike UDP which is faster but unreliable.",
    "udp": "UDP is a connectionless transport protocol. It is fast and lightweight but does not guarantee delivery or ordering.",
    "ip address": "An IP address identifies a device on a network. IPv4 is 32-bit (e.g. 192.168.1.1) and IPv6 is 128-bit.",
    "subnetting": "Subnetting divides a network into smaller subnetworks by borrowing host bits for the network portion, using a subnet mask.",
    "http": "HTTP is the request-response protocol of the web. Common methods are GET, POST, PUT, PATCH and DELETE; status codes such as 200, 404 and 500 report the result.",
    "dns": "DNS translates human-readable domain names like example.com into IP addresses.",
    "osi model": "The OSI model has seven layers: Physical, Data Link, Network, Transport, Session, Presentation and Application. It describes how data moves between systems.",
    "machine learning": "Machine learning builds models from data. Supervised learning learns from labelled examples, unsupervised learning finds structure in unlabelled data, and reinforcement learning learns from rewards.",
    "neural network": "A neural network is layers of connected units that learn weights from data. Backpropagation adjusts the weights to reduce prediction error.",
    "regression": "Regression predicts a continuous value by learning a relationship between input features and a numeric target.",
    "classification": "Classification assigns an input to one of a fixed set of categories, such as spam or not spam.",
    "overfitting": "Overfitting happens when a model memorizes training data and performs poorly on new data. Use more data, regularization, early stopping or cross-validation to reduce it.",
    "react": "React is a JavaScript library for building UIs from components. Components receive props, manage state with hooks such as useState and useEffect, and re-render when state changes.",
    "docker": "Docker packages an application and its dependencies into an image that runs as a container, making deployment consistent across machines.",
    "kubernetes": "Kubernetes orchestrates containers: it schedules pods, scales them, handles rollouts and keeps services available.",
    "git": "Git tracks changes in a repository. Use branches for separate work, commits to save snapshots, and merge or rebase to combine them.",
    "api": "An API is a defined way for software components to talk. A REST API uses HTTP methods on resources and usually exchanges JSON.",
    "jwt": "A JWT is a signed token used to prove identity in APIs. It has a header, payload and signature, so the server can verify it without storing a session.",
    "html": "HTML provides the structure of a web page using semantic tags for headings, text, links, forms and media.",
    "css": "CSS controls the presentation of HTML: selectors apply rules for colour, spacing, layout and responsive behaviour.",
    "differentiation": "Differentiation finds the rate of change of a function. Basic rules include the power, product, quotient and chain rules.",
    "integration": "Integration finds the accumulated total or area under a curve. It is the reverse of differentiation; definite integrals have limits.",
    "matrix": "A matrix is a rectangular array of numbers used to represent linear systems and transformations. Determinants and rank help solve and analyse them.",
    "photosynthesis": "Photosynthesis converts light energy, carbon dioxide and water into glucose and oxygen, mainly in the chloroplasts of plant leaves.",
    "dna": "DNA stores genetic instructions in a double helix of nucleotide pairs. It replicates before cell division and is transcribed into RNA.",
    "cell": "The cell is the basic unit of life. Its membrane controls what enters and leaves, and organelles such as the nucleus and mitochondria carry out specific functions.",
    "ledger": "A ledger is the book of accounts where journal entries are posted to debit and credit columns for each account.",
    "trial balance": "A trial balance lists ledger balances on a date to check that total debits equal total credits before preparing financial statements.",
}

STOP_WORDS = {
    "a", "an", "and", "are", "as", "at", "be", "by", "can", "do", "does", "explain",
    "for", "from", "get", "give", "hello", "hey", "hi", "how", "i", "in", "is", "it",
    "me", "my", "of", "on", "or", "please", "question", "say", "show", "so", "some",
    "that", "the", "their", "this", "to", "tell", "topic", "what", "when", "where",
    "which", "why", "with", "work", "working", "would", "you", "your", "about",
}

TOPIC_INDEX = None


def _load_topic_index():
    """Load the syllabus catalogue once, if it is available next to the service."""
    global TOPIC_INDEX
    if TOPIC_INDEX is not None:
        return TOPIC_INDEX

    TOPIC_INDEX = []
    catalog = Path(__file__).resolve().parents[2] / "scripts" / "question_catalog.py"
    if not catalog.exists():
        return TOPIC_INDEX
    try:
        spec = importlib.util.spec_from_file_location("_question_catalog", catalog)
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        subjects = {row[0]: row for row in getattr(module, "SUBJECTS", [])}
        for row in getattr(module, "TOPICS", []):
            topic_id, subject_id, name, difficulty, description, hours = row[:6]
            subject = subjects.get(subject_id) or ()
            TOPIC_INDEX.append({
                "id": topic_id,
                "name": str(name),
                "description": str(description or ""),
                "difficulty": str(difficulty or ""),
                "hours": hours,
                "subject": str(subject[3]) if len(subject) > 3 else "",
                "subject_code": str(subject[2]) if len(subject) > 2 else "",
            })
        logger.info("Chatbot loaded %d syllabus topics", len(TOPIC_INDEX))
    except Exception as exc:  # the catalogue is optional; the curated answers still work
        logger.warning("Could not load topic catalogue: %s", exc)
    return TOPIC_INDEX


def _tokens(text):
    return set(re.findall(r"[a-z][a-z0-9+#.\-]*", str(text or "").lower()))


def _find_topics(message):
    """Return the syllabus topics that best match the student's question."""
    words = _tokens(message) - STOP_WORDS
    if not words:
        return []
    lowered = str(message or "").lower()
    scored = []
    for topic in _load_topic_index():
        name_tokens = _tokens(topic["name"]) - STOP_WORDS
        desc_tokens = _tokens(topic["description"]) - STOP_WORDS
        name_hits = len(words & name_tokens)
        desc_hits = len(words & desc_tokens)
        if not name_hits and not desc_hits:
            continue
        score = (2.0 * name_hits / max(1, len(name_tokens))
                 + 0.5 * desc_hits / max(1, len(desc_tokens)))
        if topic["name"].lower() in lowered:
            score += 2.0
        scored.append((score, topic))

    if not scored:
        return []
    scored.sort(key=lambda item: item[0], reverse=True)
    best = scored[0][0]
    return [topic for score, topic in scored if score >= max(0.9, best * 0.6)][:3]


def _weak_subject_hint(context):
    """Add a short personal note when the student has weak-subject data."""
    if not isinstance(context, dict):
        return ""
    weak = context.get("weak_subjects") or []
    names = []
    for item in weak:
        if isinstance(item, dict):
            name = item.get("subject") or item.get("subject_name") or item.get("subject_code")
        else:
            name = str(item)
        if name:
            names.append(str(name))
    if not names:
        return ""
    return (" You also have weaker areas worth revising: "
            + ", ".join(names[:3]) + ".")


def _performance_hint(context):
    """Add the student's own prediction when the question is about performance."""
    if not isinstance(context, dict):
        return ""
    bits = []
    grade = context.get("predicted_grade")
    score = context.get("predicted_score")
    risk = context.get("risk_level")
    if grade:
        bits.append(f"your predicted grade is {grade}")
    if score is not None:
        bits.append(f"predicted score {score}")
    if risk:
        bits.append(f"risk level {risk}")
    if not bits:
        return ""
    return " In your latest prediction, " + " with ".join(bits) + "."


def _format_topic(topic):
    detail = str(topic.get("description") or "").rstrip(".")
    text = f"{topic.get('name', 'Topic')}: {detail}." if detail else topic.get("name", "Topic")
    subject = topic.get("subject")
    text += f" It belongs to {subject}" if subject else " It is a syllabus topic"
    difficulty = str(topic.get("difficulty") or "BEGINNER").lower()
    hours = topic.get("hours")
    if hours:
        text += f" ({difficulty}, about {hours}h)."
    else:
        text += f"."
    return text


def _context_topics(context):
    """Syllabus matches sent by Spring, searched from the live question bank."""
    if not isinstance(context, dict):
        return []
    items = context.get("syllabus") or context.get("topics") or []
    return [item for item in items if isinstance(item, dict)]


def _format_syllabus_item(item):
    """Format a live topic or an exact question from the question bank."""
    if item.get("kind") == "question" or item.get("question"):
        question = str(item.get("question") or "").strip()
        answer = str(item.get("answer") or "").strip()
        text = f"From your syllabus question bank — Question: {question}."
        if answer:
            text += f" Answer: {answer}."
        explanation = str(item.get("explanation") or "").strip().rstrip(".")
        if explanation:
            text += f" Why: {explanation}."
        topic = str(item.get("topic") or "").strip()
        subject = str(item.get("subject") or "").strip()
        if topic or subject:
            text += f" Topic: {' / '.join(x for x in (subject, topic) if x)}."
        return text
    return _format_topic(item)


def _question_terms(message):
    """Words from the student's exact question, used when no topic matches."""
    words = [w for w in sorted(_tokens(message) - STOP_WORDS) if len(w) > 2]
    return words[:6]


class ChatbotService:
    """Handles chatbot requests via Gemini / OpenAI / rules."""

    def __init__(self):
        self.provider = os.environ.get("CHATBOT_PROVIDER", "rule").lower()
        self.gemini_key = os.environ.get("GEMINI_API_KEY", "")
        self.openai_key = os.environ.get("OPENAI_API_KEY", "")
        self.model = os.environ.get("CHATBOT_MODEL", "gemini-1.5-flash")
        self.openai_model = os.environ.get("OPENAI_MODEL", "gpt-4o-mini")
        # Do not retry a provider that is failing (bad key/model/network) on
        # every message; give it a short cooldown before trying again.
        self.retry_after = {}

    @staticmethod
    def _has_real_key(key):
        return bool(key) and "your-" not in key.lower() and "here" not in key.lower()

    def chat(self, message: str, provider: str = None, context: dict = None,
             history: list = None) -> dict:
        message = str(message or "").strip()
        requested = (provider or self.provider or "rule").lower()

        if requested != "rule":
            order = [requested]
            for candidate in ("gemini", "openai"):
                if candidate not in order:
                    order.append(candidate)
            for name in order:
                key = self.gemini_key if name == "gemini" else self.openai_key
                if name not in ("gemini", "openai") or not self._has_real_key(key):
                    if name == requested:
                        logger.warning("%s key is not configured. Using another provider or rules.", name.upper())
                    continue
                if time.monotonic() < self.retry_after.get(name, 0):
                    continue
                try:
                    if name == "gemini":
                        return self._gemini(message, context, history)
                    return self._openai(message, context, history)
                except Exception as exc:
                    logger.warning("Chatbot %s error: %s", name, exc)
                    self.retry_after[name] = time.monotonic() + 300

        return self._rule_based(message, context, history)

    # ------------------------------------------------------------------ #
    def _rule_based(self, message: str, context: dict = None, history: list = None) -> dict:
        text = message.lower()
        words = _tokens(text) - STOP_WORDS

        if not text:
            return self._reply("Please type a question and I'll help you with it.", "GENERAL", 0.6)

        syllabus = _context_topics(context)
        raw_words = _tokens(text)
        if len(raw_words) <= 3 and raw_words & {"hello", "hi", "hey", "good"}:
            return self._reply("Hello! I'm your AI study assistant. Ask me about a concept, "
                               "your study plan, a doubt, or your performance.", "GREETING", 0.95)

        comparison = bool(words & {"difference", "compare", "versus", "vs"})

        # An exact syllabus question carries its own stored answer; use it
        # first, except for comparisons which must describe both concepts.
        if not comparison:
            for item in syllabus:
                if item.get("question"):
                    answer = _format_syllabus_item(item)
                    if answer:
                        return self._reply(answer + _weak_subject_hint(context),
                                           "SYLLABUS_QUESTION", 0.95)

        if comparison:
            parts = []
            for keyword, answer in CONCEPT_ANSWERS.items():
                if keyword in text:
                    parts.append(f"{keyword.title()}: {answer}")
                    if len(parts) == 2:
                        break
            if len(parts) < 2:
                for item in syllabus[:2]:
                    formatted = _format_syllabus_item(item)
                    if formatted not in parts:
                        parts.append(formatted)

            if len(parts) < 2:
                for topic in _find_topics(message)[:2]:
                    formatted = _format_topic(topic)
                    if formatted not in parts:
                        parts.append(formatted)
            if parts:
                return self._reply("Here is the comparison. " + " ".join(parts)
                                   + _weak_subject_hint(context), "COMPARISON", 0.86)

        for keyword, answer in CONCEPT_ANSWERS.items():
            if keyword in text:
                return self._reply(answer + _weak_subject_hint(context),
                                   "CONCEPT_EXPLANATION", 0.92)

        if any(word in words for word in ("study", "plan", "schedule", "revision", "revise", "prepare")):
            return self._reply("Recommended routine: 1) Revise your weakest topics first, "
                               "2) Attempt 15-20 practice MCQs daily, 3) Take one adaptive test per day, "
                               "4) Review wrong answers at night." + _weak_subject_hint(context),
                               "STUDY_GUIDANCE", 0.9)

        if any(word in words for word in ("predict", "prediction", "grade", "score", "risk", "performance")):
            return self._reply("Open the AI Prediction page to see your predicted grade and risk. "
                               "Improving attendance and daily practice is the fastest way to raise it."
                               + _performance_hint(context),
                               "PERFORMANCE_INSIGHT", 0.88)

        if any(word in words for word in ("doubt", "confused", "unclear", "difficult", "stuck")):
            return self._reply("Let's clarify it step by step. Tell me the exact topic or question "
                               "and I'll break it down for you. You can also open the topic lesson "
                               "in Subjects first.", "DOUBT_SOLVING", 0.85)

        # Prefer the live database matches; only use the static catalogue when
        # Spring could not find a topic (for example when called directly).
        topics = syllabus or _find_topics(message)
        if topics:
            answer = " ".join(_format_syllabus_item(topic) for topic in topics[:2])
            answer += " Open this topic in Subjects for a lesson, then try its practice questions."
            return self._reply(answer + _weak_subject_hint(context),
                               "CONCEPT_EXPLANATION", 0.86)

        # A repeated question means the previous answer did not help: offer a different angle.
        previous = [str(t.get("content", "")).lower()
                    for t in (history or []) if isinstance(t, dict)]
        if previous and text in previous:
            return self._reply("You asked this a moment ago. Try opening the related lesson in "
                               "Subjects, then ask me about one specific step that is unclear.",
                               "CLARIFICATION", 0.7)

        terms = _question_terms(message)
        focus = ", ".join(terms) if terms else "the main idea"
        return self._reply(
            f"For your question about {focus}: start by defining each key term, then connect "
            "them with one worked example from your subject. If you paste the exact question "
            "from the question bank, I can use its stored answer and explanation.",
            "GENERAL", 0.7)

    @staticmethod
    def _reply(reply, intent, confidence):
        return {"reply": reply, "intent": intent, "confidence": confidence,
                "provider": "rule"}

    # ------------------------------------------------------------------ #
    def _gemini(self, message: str, context: dict, history: list = None) -> dict:
        from google import genai

        client = genai.Client(api_key=self.gemini_key)
        system = ("You are an educational AI tutor for engineering students. "
                  "Answer the student's actual question clearly, concisely and helpfully. "
                  "Use the student context and conversation history when relevant. "
                  "Student context: " + json.dumps(context or {}, default=str)[:800])
        parts = [system, ""]
        for turn in (history or [])[-10:]:
            if not isinstance(turn, dict):
                continue
            role = "Assistant" if str(turn.get("role", "")).lower() == "assistant" else "Student"
            parts.append(f"{role}: {turn.get('content', '')}")
        parts.append(f"Student: {message}")
        response = client.models.generate_content(
            model=self.model,
            contents="\n".join(parts),
        )
        reply = getattr(response, "text", None) or str(response)
        return {"reply": reply, "intent": "AI", "confidence": 0.96, "provider": "gemini"}

    # ------------------------------------------------------------------ #
    def _openai(self, message: str, context: dict, history: list = None) -> dict:
        from openai import OpenAI

        client = OpenAI(api_key=self.openai_key)
        context_block = ""
        if context:
            context_block = ("Relevant student context: "
                             + json.dumps(context, default=str)[:800] + "\n\n")
        system = ("You are an educational AI tutor for engineering students. "
                  "Answer clearly, concisely and helpfully. "
                  "Use the provided student context and conversation history when answering. "
                  "Do not repeat answers you have already given.")
        messages = [{"role": "system", "content": system}]
        for turn in (history or [])[-10:]:
            if not isinstance(turn, dict):
                continue
            role = "assistant" if str(turn.get("role", "")).lower() == "assistant" else "user"
            messages.append({"role": role, "content": str(turn.get("content", ""))})
        messages.append({"role": "user", "content": context_block + message})
        response = client.chat.completions.create(
            model=self.openai_model,
            messages=messages,
            temperature=0.7,
            max_tokens=500,
        )
        return {"reply": response.choices[0].message.content,
                "intent": "AI", "confidence": 0.96, "provider": "openai"}
