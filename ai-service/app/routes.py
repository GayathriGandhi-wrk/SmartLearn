"""
Flask REST API routes for the AI service.
"""

import logging

import pandas as pd
from flask import Blueprint, jsonify, request

from app.preprocessing import FEATURE_COLUMNS

logger = logging.getLogger("routes")


def _extract_features(payload: dict) -> dict:
    """Normalize the incoming payload into the feature set the models expect."""
    features = {k: v for k, v in (payload or {}).items() if k != "features"}
    if payload and "features" in payload and isinstance(payload["features"], dict):
        features.update(payload["features"])
    for key in FEATURE_COLUMNS:
        if key not in features:
            features[key] = 0.0
    return features


def _infer_weak_subjects(features: dict) -> list:
    """Derive weak subjects from per-subject features if present."""
    weak = []
    for key in sorted(features.keys()):
        if key.startswith("subject_") and key != "subject_accuracy":
            acc = float(features[key] or 0)
            if acc < 70:
                weak.append({
                    "subject_code": key.replace("subject_", "").upper(),
                    "accuracy": round(acc, 2),
                })
    return weak


def _infer_knowledge_gaps(features: dict) -> list:
    gaps = []
    if "accuracy" in features:
        acc = float(features.get("accuracy", 0) or 0)
        if acc < 70:
            gaps.append({
                "topic_name": "Core concepts",
                "mastery_level": round(acc, 2),
                "gap_level": "HIGH" if acc < 40 else "MEDIUM",
                "recommended_hours": max(1, int((100 - acc) // 20)),
            })
    return gaps


def register_routes(app, model_manager, preprocessor, explainer,
                    planner, chatbot, question_generator, lesson_generator,
                    content_extractor, weakness_summarizer, video_quiz):
    """Register all API routes on the Flask app."""
    api = Blueprint("api", __name__, url_prefix="/api")

    # ---------------------------------------------------------------- #
    @api.get("/health")
    def health():
        return jsonify({"status": "ok", "models": list(model_manager.models.keys()),
                        "metrics": model_manager.metrics})

    # ---------------------------------------------------------------- #
    @api.post("/predict")
    def predict():
        payload = request.get_json(silent=True) or {}
        features = _extract_features(payload)
        model_name = payload.get("model_name", "ensemble")
        result = model_manager.predict(features, model_name=model_name)
        result["available"] = True
        result["input_features"] = features
        result["weak_subjects"] = _infer_weak_subjects(features)
        result["knowledge_gaps"] = _infer_knowledge_gaps(features)
        return jsonify(result)

    # ---------------------------------------------------------------- #
    @api.post("/explain/shap")
    def explain_shap():
        payload = request.get_json(silent=True) or {}
        features = _extract_features(payload)
        return jsonify({**explainer.shap(features),
                        "available": True, "input_features": features})

    # ---------------------------------------------------------------- #
    @api.post("/explain/lime")
    def explain_lime():
        payload = request.get_json(silent=True) or {}
        features = _extract_features(payload)
        return jsonify({**explainer.lime(features),
                        "available": True, "input_features": features})

    # ---------------------------------------------------------------- #
    @api.post("/planner")
    def plan():
        payload = request.get_json(silent=True) or {}
        context = payload.get("context", payload)
        if "knowledge_gaps" not in context:
            context["knowledge_gaps"] = _infer_knowledge_gaps(context)
        plan_type = payload.get("plan_type", payload.get("type", "WEEKLY"))
        total_hours = int(payload.get("total_hours", 20))
        result = planner.generate(context, plan_type=plan_type, total_hours=total_hours)
        result["available"] = True
        return jsonify(result)

    # ---------------------------------------------------------------- #
    @api.post("/chat")
    def chat():
        payload = request.get_json(silent=True) or {}
        message = payload.get("message", "")
        provider = payload.get("provider")
        context = payload.get("context")
        history = payload.get("history")
        result = chatbot.chat(message, provider=provider, context=context, history=history)
        result["available"] = True
        return jsonify(result)

    # ---------------------------------------------------------------- #
    @api.post("/weakness-summary")
    def weakness_summary():
        """
        Turn a completed quiz into a short, encouraging LLM-written summary.

        Spring sends the score plus only the questions the student missed, so
        the model can name what went wrong instead of repeating a weak-topic
        label. A rule-based summary is returned when no provider is configured.
        """
        payload = request.get_json(silent=True) or {}
        result = weakness_summarizer.summarize(payload)
        result["available"] = True
        return jsonify(result)

    # ---------------------------------------------------------------- #
    @api.post("/generate-questions")
    def generate_questions():
        """Generate fresh questions for the concept a student has just studied."""
        payload = request.get_json(silent=True) or {}
        result = question_generator.generate(
            topic=payload.get("topic", ""),
            subject=payload.get("subject", ""),
            resource_title=payload.get("resource_title", ""),
            difficulty=payload.get("difficulty", "BEGINNER"),
            count=payload.get("count", 5),
            avoid=payload.get("avoid") or [],
            provider=payload.get("provider"),
            # The concept narrows the test to what was actually learned instead
            # of the subject as a whole.
            concept=payload.get("concept", ""),
            # The transcript or page text the questions should be written from.
            # Empty when the resource could not be read, and the generator then
            # falls back to asking about the concept alone.
            source_content=payload.get("source_content", ""),
            # The shapes to write: a learned-check test asks for a mix of
            # multiple choice, fill-in-the-blank and short answer. Empty keeps
            # the old multiple-choice-only behaviour.
            types=payload.get("types"),
        )
        result["available"] = True
        return jsonify(result)

    # ---------------------------------------------------------------- #
    @api.post("/lesson")
    def lesson():
        """W3Schools-style tutorial for a topic, plus a few practice questions."""
        payload = request.get_json(silent=True) or {}
        topic = payload.get("topic", "")
        subject = payload.get("subject", "")
        difficulty = payload.get("difficulty", "BEGINNER")
        description = payload.get("description", "")
        provider = payload.get("provider")

        result = lesson_generator.generate(
            topic=topic,
            subject=subject,
            difficulty=difficulty,
            description=description,
            provider=provider,
        )

        # A handful of inline practice questions, written from the same concept
        # the lesson covers so the exercise matches what was just read.
        practice = question_generator.generate(
            topic=topic,
            subject=subject,
            difficulty=difficulty,
            count=5,
            concept=(description or topic),
            provider=provider,
        )
        result["questions"] = practice.get("questions", [])
        result["questionProvider"] = practice.get("provider")
        result["available"] = True
        return jsonify(result)

    # ---------------------------------------------------------------- #
    @api.post("/extract-content")
    def extract_content():
        """
        Read the text a student actually consumed from a resource.

        A video is trimmed to `max_seconds`, which is the point the student
        reached before pressing "I have learned up to here", so the questions
        never cover a part of the lesson they had not seen. A page has no
        position and is returned whole.
        """
        payload = request.get_json(silent=True) or {}
        result = content_extractor.extract(
            url=payload.get("url", ""),
            kind=payload.get("kind", "AUTO"),
            max_seconds=payload.get("max_seconds"),
        )
        # available=False is a real outcome here (no captions, blocked site),
        # not an error, so it is reported as a 200 with an explanation.
        return jsonify(result)

    # ---------------------------------------------------------------- #
    @api.post("/generate-video-questions")
    def generate_video_questions():
        """
        One multiple-choice question per distinct 30s/60s clip of a watched
        video. The clip itself is the source of the question, so the test can
        play it and the student answers from what they hear.
        """
        payload = request.get_json(silent=True) or {}
        result = video_quiz.generate(
            videos=payload.get("videos") or [],
            topic=payload.get("topic", ""),
            subject=payload.get("subject", ""),
            difficulty=payload.get("difficulty", "BEGINNER"),
            count=payload.get("count", 5),
            avoid=payload.get("avoid") or [],
            provider=payload.get("provider"),
        )
        result["available"] = bool(result.get("questions"))
        return jsonify(result)

    # ---------------------------------------------------------------- #
    @api.post("/train")
    def train():
        """Endpoint to (re)train models with a provided dataset."""
        payload = request.get_json(silent=True) or {}
        if payload.get("data") is None:
            df = model_manager.generate_synthetic_dataset()
        else:
            df = pd.DataFrame(payload["data"])
        model_manager.train(df, preprocessor)
        model_manager.save()
        return jsonify({"available": True, "metrics": model_manager.metrics})

    # ---------------------------------------------------------------- #
    @api.get("/models")
    def models():
        return jsonify({
            "available": True,
            "models": list(model_manager.models.keys()),
            "metrics": model_manager.metrics,
            "features": FEATURE_COLUMNS,
        })

    app.register_blueprint(api)
