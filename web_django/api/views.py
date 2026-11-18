"""DRF Views - ViewSets and APIViews"""
from rest_framework import viewsets, status, filters
from rest_framework.decorators import action, api_view, permission_classes, parser_classes
from rest_framework.permissions import IsAuthenticated, AllowAny
from rest_framework.response import Response
from rest_framework.parsers import MultiPartParser, FormParser
from django.db import transaction
from django.db.models import Count, Q
from django.db.models.functions import TruncDate
from django.utils import timezone
from datetime import timedelta
import csv
import io

from core.models import Category, Project, Task, Tag, Comment, HistoryLog
from django.contrib.auth import get_user_model
from .serializers import (
    UserSerializer, UserRegisterSerializer, UserListSerializer, CategorySerializer, TagSerializer,
    ProjectListSerializer, ProjectDetailSerializer, ProjectCreateUpdateSerializer,
    TaskListSerializer, TaskDetailSerializer, TaskCreateUpdateSerializer,
    CommentSerializer, HistoryLogSerializer
)
from .permissions import IsOwnerOrReadOnly, IsProjectMember, IsTaskAssigneeOrCreator
from .filters import TaskFilter, ProjectFilter, CategoryFilter, CommentFilter, HistoryLogFilter
from drf_spectacular.utils import extend_schema, inline_serializer
from rest_framework import serializers as drf_serializers

User = get_user_model()


# === Auth Views ===
@extend_schema(
    request=UserRegisterSerializer,
    responses={201: UserSerializer, 400: inline_serializer(
        name="RegisterError", fields={"error": drf_serializers.CharField()}
    )},
)
@api_view(['POST'])
@permission_classes([AllowAny])
def register_user(request):
    """Register new user"""
    serializer = UserRegisterSerializer(data=request.data)
    if serializer.is_valid():
        user = serializer.save()
        return Response(UserSerializer(user).data, status=status.HTTP_201_CREATED)

    errors = serializer.errors
    non_field_errors = errors.get('non_field_errors', [])
    field_errors = {
        key: value for key, value in errors.items() if key != 'non_field_errors'
    }
    messages = [str(item) for item in non_field_errors]
    messages.extend(
        f'{key}: {item}'
        for key, values in field_errors.items()
        for item in values
    )
    return Response({
        'error': ' '.join(messages),
        'detail': ' '.join(messages),
        'non_field_errors': non_field_errors,
        'field_errors': field_errors,
    }, status=status.HTTP_400_BAD_REQUEST)


@extend_schema(responses=UserListSerializer(many=True))
@api_view(['GET'])
@permission_classes([IsAuthenticated])
def list_users(request):
    """List active users (for assignee selection in mobile clients)."""
    users = User.objects.filter(is_active=True).order_by('username')
    search = request.query_params.get('search')
    if search:
        users = users.filter(
            Q(username__icontains=search)
            | Q(email__icontains=search)
            | Q(first_name__icontains=search)
            | Q(last_name__icontains=search)
        )
    page = request.query_params.get('page')
    page_size = request.query_params.get('page_size')
    # Simple non-paginated-compatible list; DRF pagination can wrap if desired
    serializer = UserListSerializer(users, many=True)
    return Response({
        'count': users.count(),
        'next': None,
        'previous': None,
        'results': serializer.data,
    })


@extend_schema(methods=['GET'], responses=UserSerializer)
@extend_schema(methods=['PUT', 'PATCH'], request=UserSerializer, responses=UserSerializer)
@api_view(['GET', 'PUT', 'PATCH'])
@permission_classes([IsAuthenticated])
def user_profile(request):
    """Get or update current user profile"""
    if request.method == 'GET':
        return Response(UserSerializer(request.user).data)
    
    serializer = UserSerializer(request.user, data=request.data, partial=True)
    if serializer.is_valid():
        serializer.save()
        return Response(serializer.data)
    return Response(serializer.errors, status=status.HTTP_400_BAD_REQUEST)


# === Category ViewSet ===
class CategoryViewSet(viewsets.ModelViewSet):
    serializer_class = CategorySerializer
    permission_classes = [IsAuthenticated, IsOwnerOrReadOnly]
    filterset_class = CategoryFilter
    search_fields = ['name']
    ordering_fields = ['name', 'created_at']
    ordering = ['name']

    def get_queryset(self):
        if getattr(self, "swagger_fake_view", False):
            return Category.objects.none()
        user = self.request.user
        if user.is_staff:
            return Category.objects.all().annotate(tasks_count=Count('tasks'))
        return Category.objects.filter(owner=user).annotate(tasks_count=Count('tasks'))


# === Tag ViewSet ===
class TagViewSet(viewsets.ReadOnlyModelViewSet):
    """Tags are global - read only for regular users"""
    queryset = Tag.objects.all().annotate(tasks_count=Count('tasks'))
    serializer_class = TagSerializer
    permission_classes = [IsAuthenticated]
    search_fields = ['name']
    ordering = ['name']


# === Project ViewSet ===
class ProjectViewSet(viewsets.ModelViewSet):
    permission_classes = [IsAuthenticated, IsProjectMember]
    filterset_class = ProjectFilter
    search_fields = ['title', 'description']
    ordering_fields = ['title', 'created_at']
    ordering = ['-created_at']

    def get_serializer_class(self):
        if self.action == 'list':
            return ProjectListSerializer
        if self.action in ['create', 'update', 'partial_update']:
            return ProjectCreateUpdateSerializer
        return ProjectDetailSerializer

    def get_queryset(self):
        if getattr(self, "swagger_fake_view", False):
            return Project.objects.none()
        user = self.request.user
        if user.is_staff:
            return Project.objects.all().annotate(
                tasks_count=Count('tasks'),
                active_tasks_count=Count('tasks', filter=~Q(tasks__status='archived')),
                members_count=Count('members')
            ).prefetch_related('members')
        return Project.objects.filter(
            Q(owner=user) | Q(members=user)
        ).distinct().annotate(
            tasks_count=Count('tasks'),
            active_tasks_count=Count('tasks', filter=~Q(tasks__status='archived')),
            members_count=Count('members')
        ).prefetch_related('members')


# === Task ViewSet ===
class TaskViewSet(viewsets.ModelViewSet):
    permission_classes = [IsAuthenticated, IsTaskAssigneeOrCreator]
    filterset_class = TaskFilter
    search_fields = ['title', 'description']
    ordering_fields = ['priority', 'due_date', 'created_at', 'updated_at', 'status']
    ordering = ['-priority', 'due_date', '-created_at']

    def get_serializer_class(self):
        if self.action == 'list':
            return TaskListSerializer
        if self.action in ['create', 'update', 'partial_update']:
            return TaskCreateUpdateSerializer
        return TaskDetailSerializer

    def get_queryset(self):
        if getattr(self, "swagger_fake_view", False):
            return Task.objects.none()
        user = self.request.user
        if user.is_staff:
            return Task.objects.all().select_related(
                'project', 'category', 'assignee', 'created_by'
            ).prefetch_related('tags').annotate(comments_count=Count('comments'))

        return Task.objects.filter(
            Q(created_by=user)
            | Q(assignee=user)
            | Q(project__owner=user)
            | Q(project__members=user)
        ).distinct().select_related(
            'project', 'category', 'assignee', 'created_by'
        ).prefetch_related('tags').annotate(comments_count=Count('comments'))

    @action(detail=True, methods=['post'])
    def change_status(self, request, pk=None):
        """Quick status change endpoint"""
        task = self.get_object()
        new_status = request.data.get('status')
        if new_status not in dict(Task.STATUS_CHOICES):
            return Response({'error': 'Invalid status'}, status=status.HTTP_400_BAD_REQUEST)
        
        old_status = task.status
        task.status = new_status
        task.save(update_fields=['status', 'updated_at'])
        
        HistoryLog.objects.create(
            user=request.user, task=task, action='status_changed',
            old_value=old_status, new_value=new_status
        )
        return Response(TaskDetailSerializer(task, context={'request': request}).data)

    @extend_schema(
        request=inline_serializer(
            name="BulkUpdateRequest",
            fields={
                "task_ids": drf_serializers.ListField(
                    child=drf_serializers.IntegerField()
                ),
                "updates": drf_serializers.DictField(),
            },
        ),
        responses={
            200: inline_serializer(
                name="BulkUpdateResult",
                fields={
                    "updated_count": drf_serializers.IntegerField(),
                    "updated_ids": drf_serializers.ListField(
                        child=drf_serializers.IntegerField()
                    ),
                    "failed_ids": drf_serializers.ListField(
                        child=drf_serializers.IntegerField()
                    ),
                },
            )
        },
    )
    @action(detail=False, methods=['patch'], url_path='bulk')
    def bulk_update(self, request):
        """Atomically apply the same partial update to several accessible tasks.

        Updates are validated through TaskCreateUpdateSerializer, so field
        choices, project access, and automatic HistoryLog entries all behave
        exactly as they do for a normal PATCH /api/tasks/{id}/.
        """
        task_ids = request.data.get('task_ids')
        updates = request.data.get('updates')

        if not isinstance(task_ids, list) or not task_ids:
            return Response(
                {'task_ids': ['Необходимо передать непустой список task_ids.']},
                status=status.HTTP_400_BAD_REQUEST,
            )
        if not isinstance(updates, dict) or not updates:
            return Response(
                {'updates': ['Необходимо передать непустой объект updates.']},
                status=status.HTTP_400_BAD_REQUEST,
            )

        writable_fields = set(TaskCreateUpdateSerializer.Meta.fields) - {'id'}
        unknown_fields = sorted(set(updates) - writable_fields)
        if unknown_fields:
            return Response(
                {'updates': [f'Неподдерживаемые поля: {", ".join(unknown_fields)}.']},
                status=status.HTTP_400_BAD_REQUEST,
            )

        normalized_ids = []
        for item in task_ids:
            try:
                normalized_ids.append(int(item))
            except (TypeError, ValueError):
                return Response(
                    {'task_ids': ['Все task_ids должны быть целыми числами.']},
                    status=status.HTTP_400_BAD_REQUEST,
                )
        normalized_ids = list(dict.fromkeys(normalized_ids))

        tasks = list(self.get_queryset().filter(pk__in=normalized_ids))
        found_ids = {task.pk for task in tasks}
        missing_ids = [pk for pk in normalized_ids if pk not in found_ids]
        if missing_ids:
            return Response(
                {'task_ids': [
                    f'Задачи не найдены или нет доступа: '
                    f'{", ".join(str(pk) for pk in missing_ids)}.'
                ]},
                status=status.HTTP_404_NOT_FOUND,
            )

        # Object-level permissions must be checked before any write happens.
        for task in tasks:
            self.check_object_permissions(request, task)

        serializers = []
        for task in tasks:
            serializer = TaskCreateUpdateSerializer(
                task,
                data=updates,
                partial=True,
                context=self.get_serializer_context(),
            )
            serializer.is_valid(raise_exception=True)
            serializers.append(serializer)

        with transaction.atomic():
            for serializer in serializers:
                serializer.save()

        updated_ids = [serializer.instance.pk for serializer in serializers]
        return Response({
            'updated_count': len(updated_ids),
            'updated_ids': updated_ids,
            'failed_ids': missing_ids,
        })

    
# === Comment ViewSet ===
class CommentViewSet(viewsets.ModelViewSet):
    serializer_class = CommentSerializer
    permission_classes = [IsAuthenticated, IsOwnerOrReadOnly]
    filterset_class = CommentFilter
    ordering = ['created_at']

    def get_queryset(self):
        if getattr(self, "swagger_fake_view", False):
            return Comment.objects.none()
        user = self.request.user
        if user.is_staff:
            return Comment.objects.all().select_related('task', 'author')
        return Comment.objects.filter(
            Q(task__created_by=user)
            | Q(task__assignee=user)
            | Q(task__project__owner=user)
            | Q(task__project__members=user)
        ).distinct().select_related('task', 'author')

    def perform_destroy(self, instance):
        task = instance.task
        HistoryLog.objects.create(
            user=self.request.user, task=task, action='comment_deleted',
            old_value={'comment_id': instance.id, 'text': instance.text[:100]}
        )
        instance.delete()


# === HistoryLog ViewSet ===
class HistoryLogViewSet(viewsets.ReadOnlyModelViewSet):
    serializer_class = HistoryLogSerializer
    # Needed for schema generation: get_queryset() depends on the current user.
    queryset = HistoryLog.objects.none()
    permission_classes = [IsAuthenticated]
    filterset_class = HistoryLogFilter
    ordering = ['-timestamp']

    def get_queryset(self):
        queryset = HistoryLog.objects.all().select_related('user', 'task')
        user = self.request.user
        if user.is_staff:
            return queryset
        return queryset.filter(
            Q(user=user)
            | Q(task__created_by=user)
            | Q(task__assignee=user)
            | Q(task__project__owner=user)
            | Q(task__project__members=user)
        ).distinct()


# === Analytics Endpoint ===
@extend_schema(
    responses={
        200: inline_serializer(
            name="AnalyticsSummary",
            fields={
                "total_tasks": drf_serializers.IntegerField(),
                "by_status": drf_serializers.DictField(),
                "by_priority": drf_serializers.DictField(),
                "overdue_count": drf_serializers.IntegerField(),
                "due_this_week": drf_serializers.IntegerField(),
                "daily_activity": drf_serializers.ListField(),
                "top_projects": drf_serializers.ListField(),
            },
        )
    }
)
@api_view(['GET'])
@permission_classes([IsAuthenticated])
def analytics_summary(request):
    """Dashboard analytics summary"""
    user = request.user
    now = timezone.now()
    month_ago = now - timedelta(days=30)

    # Base queryset
    if user.is_staff:
        tasks = Task.objects.all()
    else:
        tasks = Task.objects.filter(
            Q(created_by=user)
            | Q(assignee=user)
            | Q(project__owner=user)
            | Q(project__members=user)
        ).distinct()

    total = tasks.count()
    by_status = dict(tasks.values_list('status').annotate(count=Count('id')))
    by_priority = dict(tasks.values_list('priority').annotate(count=Count('id')))
    
    overdue = tasks.filter(
        due_date__lt=now
    ).exclude(status__in=['done', 'archived']).count()
    
    due_this_week = tasks.filter(
        due_date__gte=now, due_date__lte=now + timedelta(days=7)
    ).exclude(status__in=['done', 'archived']).count()

    # Activity last 30 days (daily counts)
    daily_activity = list(
        tasks.filter(created_at__gte=month_ago)
        .annotate(date=TruncDate('created_at'))
        .values('date')
        .annotate(count=Count('id'))
        .order_by('date')
    )

    # Top projects by task count
    top_projects = list(
        tasks.values('project__title')
        .annotate(count=Count('id'))
        .order_by('-count')[:5]
    )

    return Response({
        'total_tasks': total,
        'by_status': by_status,
        'by_priority': by_priority,
        'overdue_count': overdue,
        'due_this_week': due_this_week,
        'daily_activity': daily_activity,
        'top_projects': top_projects,
    })


# === CSV Import Endpoint ===
@extend_schema(
    request={
        "multipart/form-data": {
            "type": "object",
            "properties": {
                "file": {"type": "string", "format": "binary"},
                "type": {"type": "string", "enum": ["tasks", "categories"]},
                "project_id": {"type": "integer"},
            },
            "required": ["file"],
        }
    },
    responses={
        200: inline_serializer(
            name="CSVImportResult",
            fields={
                "created": drf_serializers.IntegerField(),
                "errors": drf_serializers.ListField(child=drf_serializers.CharField()),
                "total_errors": drf_serializers.IntegerField(),
            },
        )
    },
)
@api_view(['POST'])
@permission_classes([IsAuthenticated])
@parser_classes([MultiPartParser, FormParser])
def import_csv(request):
    """Import tasks or categories from CSV"""
    import_type = request.data.get('type', 'tasks')  # 'tasks' or 'categories'
    csv_file = request.FILES.get('file')
    default_project_id = request.data.get('project_id')

    if not csv_file:
        return Response({'error': 'No file provided'}, status=status.HTTP_400_BAD_REQUEST)

    if not csv_file.name.endswith('.csv'):
        return Response({'error': 'File must be CSV'}, status=status.HTTP_400_BAD_REQUEST)

    try:
        decoded = csv_file.read().decode('utf-8')
        reader = csv.DictReader(io.StringIO(decoded))
    except UnicodeDecodeError:
        return Response({'error': 'File must be UTF-8 encoded'}, status=status.HTTP_400_BAD_REQUEST)

    created = 0
    errors = []

    if import_type == 'categories':
        for i, row in enumerate(reader, 2):
            try:
                name = row.get('name', '').strip()
                color = row.get('color', '#3B82F6').strip()
                if not name:
                    errors.append(f'Row {i}: name is required')
                    continue
                Category.objects.get_or_create(
                    owner=request.user, name=name,
                    defaults={'color': color}
                )
                created += 1
            except Exception as e:
                errors.append(f'Row {i}: {str(e)}')
    else:  # tasks
        default_project = None
        if default_project_id:
            default_project = Project.objects.filter(
                Q(owner=request.user) | Q(members=request.user),
                pk=default_project_id,
            ).distinct().first()

        for i, row in enumerate(reader, 2):
            try:
                title = row.get('title', '').strip()
                project_title = row.get('project', '').strip()
                status_val = row.get('status', 'todo').strip()
                priority_val = row.get('priority', 'medium').strip()

                if not title:
                    errors.append(f'Row {i}: title is required')
                    continue

                # Find project
                project = None
                if project_title:
                    project = Project.objects.filter(
                        Q(owner=request.user) | Q(members=request.user),
                        title=project_title
                    ).first()
                if not project:
                    project = default_project
                if not project:
                    errors.append(f'Row {i}: project "{project_title}" not found')
                    continue

                # Category
                category = None
                cat_name = row.get('category', '').strip()
                if cat_name:
                    category = Category.objects.filter(owner=request.user, name=cat_name).first()

                # Assignee
                assignee = None
                assignee_email = row.get('assignee_email', '').strip()
                if assignee_email:
                    assignee = User.objects.filter(email=assignee_email).first()

                # Due date
                due_date = None
                due_str = row.get('due_date', '').strip()
                if due_str:
                    try:
                        due_date = timezone.datetime.fromisoformat(due_str)
                        if timezone.is_naive(due_date):
                            due_date = timezone.make_aware(due_date)
                    except ValueError:
                        errors.append(f'Row {i}: invalid date format {due_str}')

                # Validate status/priority
                if status_val not in dict(Task.STATUS_CHOICES):
                    status_val = 'todo'
                if priority_val not in dict(Task.PRIORITY_CHOICES):
                    priority_val = 'medium'

                task = Task.objects.create(
                    title=title,
                    description=row.get('description', '').strip(),
                    status=status_val,
                    priority=priority_val,
                    due_date=due_date,
                    project=project,
                    category=category,
                    assignee=assignee,
                    created_by=request.user,
                )
                HistoryLog.objects.create(
                    user=request.user,
                    task=task,
                    action='created',
                    new_value={'title': task.title, 'project': task.project.title},
                )

                # Tags
                tags_str = row.get('tags', '').strip()
                if tags_str:
                    tag_names = [t.strip() for t in tags_str.split(',') if t.strip()]
                    for tag_name in tag_names:
                        tag, _ = Tag.objects.get_or_create(
                            name=tag_name, defaults={'color': '#64748B'}
                        )
                        task.tags.add(tag)

                created += 1
            except Exception as e:
                errors.append(f'Row {i}: {str(e)}')

    return Response({
        'created': created,
        'errors': errors[:20],  # Limit errors in response
        'total_errors': len(errors)
    })