from django.urls import path

from analytics import views

urlpatterns = [
    path("", views.index, name="index"),
    path("schema", views.index, name="schema-page"),
    path("health", views.index, name="health-page"),
    path("api/health", views.health, name="api-health"),
    path("api/schema", views.schema, name="api-schema"),
    path("api/query", views.query, name="api-query"),
]
