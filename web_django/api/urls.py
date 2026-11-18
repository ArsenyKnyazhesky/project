"""API URL patterns"""
from django.urls import path, include
from rest_framework.routers import DefaultRouter
from rest_framework_simplejwt.views import (
    TokenObtainPairView, TokenRefreshView, TokenVerifyView
)
from . import views

router = DefaultRouter()
router.register(r'categories', views.CategoryViewSet, basename='category')
router.register(r'tags', views.TagViewSet, basename='tag')
router.register(r'projects', views.ProjectViewSet, basename='project')
router.register(r'tasks', views.TaskViewSet, basename='task')
router.register(r'comments', views.CommentViewSet, basename='comment')
router.register(r'history', views.HistoryLogViewSet, basename='history')

urlpatterns = [
    # Router URLs
    path('', include(router.urls)),
    
    # JWT Auth
    path('token/', TokenObtainPairView.as_view(), name='token_obtain_pair'),
    path('token/refresh/', TokenRefreshView.as_view(), name='token_refresh'),
    path('token/verify/', TokenVerifyView.as_view(), name='token_verify'),
    
    # Custom auth
    path('users/', views.list_users, name='user_list'),
    path('users/register/', views.register_user, name='user_register'),
    path('users/me/', views.user_profile, name='user_profile'),
    
    # Analytics
    path('analytics/summary/', views.analytics_summary, name='analytics_summary'),
    
    # CSV Import
    path('import/csv/', views.import_csv, name='import_csv'),
]