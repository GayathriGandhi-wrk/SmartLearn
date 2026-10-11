"""
AI study plan generation (daily / weekly / monthly / exam).
"""

from datetime import date, timedelta


class StudyPlanner:
    """Builds structured daily/weekly/monthly/exam study plans."""

    def generate(self, context: dict, plan_type: str = "WEEKLY", total_hours: int = 20) -> dict:
        plan_type = (plan_type or "WEEKLY").upper()
        gaps = context.get("knowledge_gaps", [])
        topics = [g["topic_name"] for g in gaps[:5]] or ["General Revision"]

        days = {"DAILY": 1, "WEEKLY": 7, "MONTHLY": 30, "EXAM": max(7, total_hours // 4)}.get(plan_type, 7)
        hours_per_day = max(1, total_hours // max(days, 1))

        tasks = []
        start = date.today()
        for i in range(days):
            topic = topics[i % len(topics)]
            tasks.append({
                "day": f"Day {i + 1}",
                "date": (start + timedelta(days=i)).isoformat(),
                "topic": topic,
                "hours": hours_per_day,
                "action": f"Revise {topic} and attempt practice MCQs",
            })

        return {
            "plan_type": plan_type,
            "start_date": start.isoformat(),
            "end_date": (start + timedelta(days=days - 1)).isoformat(),
            "total_hours": total_hours,
            "tasks": tasks,
        }
