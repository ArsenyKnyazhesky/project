"""Admin configuration for core models"""
from django.contrib import admin
from django.utils.html import format_html
from .models import Category, Project, ProjectMember, Tag, Task, TaskTag, Comment, HistoryLog


@admin.register(Category)
class CategoryAdmin(admin.ModelAdmin):
    list_display = ['name', 'color_preview', 'parent', 'owner', 'created_at']
    list_filter = ['owner', 'created_at']
    search_fields = ['name', 'owner__username']
    readonly_fields = ['created_at']
    autocomplete_fields = ['parent', 'owner']

    def color_preview(self, obj):
        return format_html('<span style="display:inline-block;width:20px;height:20px;background:{};border-radius:3px;"></span>', obj.color)
    color_preview.short_description = 'Цвет'


class ProjectMemberInline(admin.TabularInline):
    model = ProjectMember
    extra = 1
    autocomplete_fields = ['user']
    verbose_name = 'Участник'
    verbose_name_plural = 'Участники'


@admin.register(Project)
class ProjectAdmin(admin.ModelAdmin):
    list_display = ['title', 'owner', 'is_archived', 'members_count', 'tasks_count', 'created_at']
    list_filter = ['is_archived', 'owner', 'created_at']
    search_fields = ['title', 'description', 'owner__username']
    readonly_fields = ['created_at']
    inlines = [ProjectMemberInline]
    autocomplete_fields = ['owner']

    def members_count(self, obj):
        return obj.members.count()
    members_count.short_description = 'Участников'

    def tasks_count(self, obj):
        return obj.tasks.count()
    tasks_count.short_description = 'Задач'


@admin.register(Tag)
class TagAdmin(admin.ModelAdmin):
    list_display = ['name', 'color_preview']
    search_fields = ['name']

    def color_preview(self, obj):
        return format_html('<span style="display:inline-block;width:20px;height:20px;background:{};border-radius:3px;"></span>', obj.color)
    color_preview.short_description = 'Цвет'


class TaskTagInline(admin.TabularInline):
    model = TaskTag
    extra = 1
    autocomplete_fields = ['tag']
    verbose_name = 'Тег'
    verbose_name_plural = 'Теги'


class CommentInline(admin.TabularInline):
    model = Comment
    extra = 0
    readonly_fields = ['author', 'created_at', 'updated_at']
    fields = ['author', 'text', 'created_at', 'updated_at']
    can_delete = False
    verbose_name = 'Комментарий'
    verbose_name_plural = 'Комментарии'

    def has_add_permission(self, request, obj=None):
        return False


@admin.register(Task)
class TaskAdmin(admin.ModelAdmin):
    list_display = ['title', 'project', 'status_badge', 'priority_badge', 'assignee', 'category', 'due_date', 'is_overdue', 'created_at']
    list_filter = ['status', 'priority', 'project', 'category', 'assignee', 'created_at', 'due_date']
    search_fields = ['title', 'description', 'project__title', 'assignee__username']
    readonly_fields = ['created_at', 'updated_at', 'created_by']
    autocomplete_fields = ['project', 'category', 'assignee', 'tags']
    inlines = [TaskTagInline, CommentInline]
    date_hierarchy = 'created_at'
    list_per_page = 25

    fieldsets = (
        ('Основное', {'fields': ('title', 'description', 'project')}),
        ('Статус и приоритет', {'fields': ('status', 'priority', 'due_date')}),
        ('Назначение', {'fields': ('category', 'assignee', 'created_by')}),
        ('Системное', {'fields': ('created_at', 'updated_at'), 'classes': ('collapse',)}),
    )

    def status_badge(self, obj):
        colors = {
            'todo': '#64748B',
            'in_progress': '#3B82F6',
            'done': '#22C55E',
            'archived': '#94A3B8',
        }
        return format_html(
            '<span style="background:{};color:white;padding:2px 8px;border-radius:10px;font-size:11px;">{}</span>',
            colors.get(obj.status, '#64748B'), obj.get_status_display()
        )
    status_badge.short_description = 'Статус'

    def priority_badge(self, obj):
        colors = {'low': '#22C55E', 'medium': '#F59E0B', 'high': '#EF4444'}
        return format_html(
            '<span style="background:{};color:white;padding:2px 8px;border-radius:10px;font-size:11px;">{}</span>',
            colors.get(obj.priority, '#64748B'), obj.get_priority_display()
        )
    priority_badge.short_description = 'Приоритет'

    def is_overdue(self, obj):
        if obj.is_overdue:
            return format_html('<span style="color:#EF4444;">⚠ Просрочено</span>')
        return '—'
    is_overdue.short_description = 'Срок'

    def save_model(self, request, obj, form, change):
        if not change:
            obj.created_by = request.user
        super().save_model(request, obj, form, change)


@admin.register(Comment)
class CommentAdmin(admin.ModelAdmin):
    list_display = ['task', 'author', 'text_preview', 'created_at']
    list_filter = ['created_at', 'author']
    search_fields = ['text', 'task__title', 'author__username']
    readonly_fields = ['created_at', 'updated_at']
    autocomplete_fields = ['task', 'author']

    def text_preview(self, obj):
        return obj.text[:100] + ('…' if len(obj.text) > 100 else '')
    text_preview.short_description = 'Текст'


@admin.register(HistoryLog)
class HistoryLogAdmin(admin.ModelAdmin):
    list_display = ['timestamp', 'user', 'task', 'action', 'short_changes']
    list_filter = ['action', 'timestamp', 'user']
    search_fields = ['user__username', 'task__title', 'action']
    readonly_fields = ['user', 'task', 'action', 'old_value', 'new_value', 'timestamp']
    date_hierarchy = 'timestamp'
    list_per_page = 50

    def has_add_permission(self, request):
        return False

    def has_change_permission(self, request, obj=None):
        return False

    def short_changes(self, obj):
        if obj.old_value or obj.new_value:
            return format_html('<code>{} → {}</code>',
                str(obj.old_value)[:50], str(obj.new_value)[:50])
        return '—'
    short_changes.short_description = 'Изменения'