"""Custom permissions for API"""
from rest_framework import permissions


class IsOwnerOrReadOnly(permissions.BasePermission):
    """
    Object-level permission to only allow owners of an object to edit it.
    Assumes the model instance has an `owner` or `created_by` attribute.
    """
    def has_object_permission(self, request, view, obj):
        if request.method in permissions.SAFE_METHODS:
            return True
        # Check various ownership fields
        return any([
            getattr(obj, 'owner', None) == request.user,
            getattr(obj, 'created_by', None) == request.user,
            getattr(obj, 'author', None) == request.user,
            request.user.is_staff,
        ])


class IsProjectMember(permissions.BasePermission):
    """
    Permission to access project-related objects.
    User must be owner or member of the project.
    """
    def has_permission(self, request, view):
        return request.user.is_authenticated

    def has_object_permission(self, request, view, obj):
        # For Task: check project membership
        project = getattr(obj, 'project', None)
        if project:
            return (
                project.owner == request.user or
                project.members.filter(pk=request.user.pk).exists() or
                request.user.is_staff
            )
        # For Project: check direct membership
        if hasattr(obj, 'owner'):
            return (
                obj.owner == request.user or
                obj.members.filter(pk=request.user.pk).exists() or
                request.user.is_staff
            )
        return request.user.is_staff


class IsAdminUserOrReadOnly(permissions.BasePermission):
    """Admin full access, others read-only"""
    def has_permission(self, request, view):
        if request.method in permissions.SAFE_METHODS:
            return request.user.is_authenticated
        return request.user.is_staff


class IsTaskAssigneeOrCreator(permissions.BasePermission):
    """Task assignee, creator, or project owner can modify"""
    def has_object_permission(self, request, view, obj):
        if request.method in permissions.SAFE_METHODS:
            return True
        return (
            obj.created_by == request.user or
            obj.assignee == request.user or
            obj.project.owner == request.user or
            request.user.is_staff
        )