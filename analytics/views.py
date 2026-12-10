import json
from json import JSONDecodeError

from django.conf import settings
from django.core.exceptions import ImproperlyConfigured
from django.core.serializers.json import DjangoJSONEncoder
from django.db import DatabaseError, connection
from django.http import JsonResponse
from django.shortcuts import render
from django.views.decorators.http import require_GET, require_POST

from .services.groq import GroqUnavailable
from .services.query import QueryService, QueryUnavailable
from .services.schema import get_schema
from .services.sql_safety import UnsafeQueryError


def index(request):
    return render(request, "analytics/index.html")


@require_GET
def schema(request):
    try:
        return JsonResponse(get_schema(), safe=False)
    except (DatabaseError, ImproperlyConfigured) as exc:
        return JsonResponse({"message": f"Could not read database schema: {exc}"}, status=503)


@require_GET
def health(request):
    try:
        with connection.cursor() as cursor:
            cursor.execute("SELECT 1")
            cursor.fetchone()
    except DatabaseError as exc:
        return JsonResponse({"message": f"Database health check failed: {exc}"}, status=503)
    return JsonResponse(
        {
            "status": "ok",
            "database": "connected",
            "groqConfigured": bool(settings.GROQ_API_KEY.strip()),
            "model": settings.GROQ_MODEL,
        }
    )


@require_POST
def query(request):
    try:
        payload = json.loads(request.body)
    except (JSONDecodeError, UnicodeDecodeError):
        return JsonResponse({"message": "Please submit valid JSON."}, status=400)
    question = payload.get("question") if isinstance(payload, dict) else None
    if not isinstance(question, str) or not question.strip():
        return JsonResponse({"message": "Please enter a question."}, status=400)
    question = question.strip()
    if len(question) > 1000:
        return JsonResponse({"message": "Question must be 1000 characters or fewer."}, status=400)
    try:
        result = QueryService().answer(question)
    except UnsafeQueryError as exc:
        return JsonResponse({"message": str(exc)}, status=400)
    except (GroqUnavailable, QueryUnavailable, DatabaseError) as exc:
        return JsonResponse({"message": str(exc)}, status=503)
    return JsonResponse(result, encoder=DjangoJSONEncoder)
