"""DRF Serializers for all models"""
from rest_framework import serializers
from rest_framework.validators import UniqueTogetherValidator
from django.contrib.auth import get_user_model
from core.models import Category, Project, ProjectMember, Task, Tag, Comment, HistoryLog

User = get_user_model()


# === User Serializers ===
class UserSerializer(serializers.ModelSerializer):
    full_name = serializers.CharField(source='get_full_name', read_only=True)
    
    class Meta:
        model = User
        fields = ['id', 'username', 'email', 'first_name', 'last_name', 'full_name', 'date_joined', 'is_staff']
        read_only_fields = ['id', 'date_joined', 'is_staff']


class UserListSerializer(serializers.ModelSerializer):
    full_name = serializers.CharField(source='get_full_name', read_only=True)

    class Meta:
        model = User
        fields = ['id', 'username', 'email', 'first_name', 'last_name', 'full_name', 'date_joined', 'is_staff']
        read_only_fields = fields


class UserRegisterSerializer(serializers.ModelSerializer):
    password = serializers.CharField(write_only=True, min_length=8)
    password_confirm = serializers.CharField(write_only=True, label='Подтверждение пароля')

    class Meta:
        model = User
        fields = ['username', 'email', 'first_name', 'last_name', 'password', 'password_confirm']

    def validate(self, attrs):
        if attrs['password'] != attrs['password_confirm']:
            raise serializers.ValidationError({'password_confirm': 'Пароли не совпадают.'})
        return attrs

    def create(self, validated_data):
        validated_data.pop('password_confirm')
        user = User.objects.create_user(**validated_data)
        return user


# === Category Serializers ===
class CategorySerializer(serializers.ModelSerializer):
    tasks_count = serializers.IntegerField(read_only=True)
    owner = UserSerializer(read_only=True)
    owner_id = serializers.PrimaryKeyRelatedField(
        queryset=User.objects.all(), source='owner', write_only=True, required=False
    )
    parent_id = serializers.PrimaryKeyRelatedField(
        queryset=Category.objects.all(), source='parent', required=False, allow_null=True
    )

    class Meta:
        model = Category
        fields = ['id', 'name', 'color', 'owner', 'owner_id', 'parent_id', 'tasks_count', 'created_at']
        read_only_fields = ['id', 'created_at', 'tasks_count']

    def get_validators(self):
        # DRF автоматически создаёт UniqueTogetherValidator для (owner, name),
        # но он требует от клиента явно передавать owner_id. Это поле необязательное,
        # владелец подставляется сервером из пользователя запроса, поэтому проверку
        # уникальности выполняем в validate().
        return [
            validator for validator in super().get_validators()
            if not (isinstance(validator, UniqueTogetherValidator)
                    and 'owner_id' in validator.fields)
        ]

    def validate(self, attrs):
        attrs = super().validate(attrs)
        request = self.context.get('request')
        owner = attrs.get('owner')
        if owner is None and request is not None and request.user.is_authenticated:
            owner = request.user

        if owner is not None:
            queryset = Category.objects.filter(owner=owner, name=attrs.get('name'))
            if self.instance is not None:
                queryset = queryset.exclude(pk=self.instance.pk)
            if queryset.exists():
                raise serializers.ValidationError(
                    {'name': 'Категория с таким названием уже существует.'}
                )
        return attrs

    def create(self, validated_data):
        validated_data['owner'] = self.context['request'].user
        return super().create(validated_data)

    def validate_parent_id(self, value):
        if value and self.instance and value.pk == self.instance.pk:
            raise serializers.ValidationError('Категория не может быть родителем самой себя.')
        return value


# === Tag Serializers ===
class TagSerializer(serializers.ModelSerializer):
    tasks_count = serializers.IntegerField(read_only=True)

    class Meta:
        model = Tag
        fields = ['id', 'name', 'color', 'tasks_count']
        read_only_fields = ['id', 'tasks_count']


# === Project Serializers ===
class ProjectMemberSerializer(serializers.ModelSerializer):
    user = UserSerializer(read_only=True)
    user_id = serializers.PrimaryKeyRelatedField(
        queryset=User.objects.all(), source='user', write_only=True
    )

    class Meta:
        model = ProjectMember
        fields = ['id', 'user', 'user_id', 'role', 'joined_at']
        read_only_fields = ['id', 'joined_at']


class ProjectListSerializer(serializers.ModelSerializer):
    """Lightweight serializer for lists"""
    owner = UserSerializer(read_only=True)
    tasks_count = serializers.IntegerField(read_only=True)
    active_tasks_count = serializers.IntegerField(read_only=True)
    members_count = serializers.IntegerField(read_only=True)

    class Meta:
        model = Project
        fields = ['id', 'title', 'description', 'owner', 'is_archived', 
                  'tasks_count', 'active_tasks_count', 'members_count', 'created_at']


class ProjectDetailSerializer(ProjectListSerializer):
    members = ProjectMemberSerializer(source='projectmember_set', many=True, read_only=True)

    class Meta(ProjectListSerializer.Meta):
        fields = ProjectListSerializer.Meta.fields + ['members']


class ProjectCreateUpdateSerializer(serializers.ModelSerializer):
    member_ids = serializers.ListField(
        child=serializers.IntegerField(), write_only=True, required=False
    )
    member_roles = serializers.DictField(
        child=serializers.ChoiceField(choices=ProjectMember.ROLE_CHOICES),
        write_only=True, required=False
    )

    class Meta:
        model = Project
        fields = ['id', 'title', 'description', 'is_archived', 'member_ids', 'member_roles']
        read_only_fields = ['id']

    def create(self, validated_data):
        member_ids = validated_data.pop('member_ids', [])
        member_roles = validated_data.pop('member_roles', {})
        validated_data['owner'] = self.context['request'].user
        project = super().create(validated_data)
        self._sync_members(project, member_ids, member_roles)
        return project

    def update(self, instance, validated_data):
        member_ids = validated_data.pop('member_ids', None)
        member_roles = validated_data.pop('member_roles', None)
        project = super().update(instance, validated_data)
        if member_ids is not None:
            self._sync_members(project, member_ids, member_roles or {})
        return project

    def _sync_members(self, project, member_ids, member_roles):
        member_ids = [int(user_id) for user_id in (member_ids or [])]
        valid_ids = set(
            User.objects.filter(pk__in=member_ids).values_list('pk', flat=True)
        )
        invalid_ids = [user_id for user_id in member_ids if user_id not in valid_ids]
        if invalid_ids:
            raise serializers.ValidationError({
                'member_ids': [
                    f'Пользователи не найдены: {", ".join(str(pk) for pk in invalid_ids)}.'
                ]
            })

        # Remove memberships, never User objects. project.members is a User queryset,
        # so deleting from it would delete accounts and all their related data.
        project.projectmember_set.exclude(user_id__in=member_ids)\
            .exclude(user_id=project.owner_id).delete()

        # Add/update members. The owner is not stored as a separate member row.
        for user_id in member_ids:
            if user_id == project.owner_id:
                continue
            role = member_roles.get(str(user_id), 'member')
            ProjectMember.objects.update_or_create(
                project=project, user_id=user_id,
                defaults={'role': role}
            )


# === Task Serializers ===
class TaskListSerializer(serializers.ModelSerializer):
    """Lightweight serializer for task lists"""
    project = serializers.StringRelatedField()
    project_id = serializers.IntegerField(read_only=True)
    category = serializers.StringRelatedField()
    assignee = UserSerializer(read_only=True)
    created_by = UserSerializer(read_only=True)
    tags = TagSerializer(many=True, read_only=True)
    is_overdue = serializers.BooleanField(read_only=True)
    days_until_due = serializers.IntegerField(read_only=True)

    class Meta:
        model = Task
        fields = ['id', 'title', 'status', 'priority', 'due_date', 'project', 'project_id',
                  'category', 'assignee', 'created_by', 'tags', 'is_overdue', 'days_until_due',
                  'created_at', 'updated_at']


class TaskDetailSerializer(TaskListSerializer):
    description = serializers.CharField()
    comments_count = serializers.IntegerField(read_only=True)

    class Meta(TaskListSerializer.Meta):
        fields = TaskListSerializer.Meta.fields + ['description', 'comments_count']


class TaskCreateUpdateSerializer(serializers.ModelSerializer):
    tags = serializers.PrimaryKeyRelatedField(
        queryset=Tag.objects.all(), many=True, required=False
    )
    category_id = serializers.PrimaryKeyRelatedField(
        queryset=Category.objects.all(), source='category', required=False, allow_null=True
    )
    assignee_id = serializers.PrimaryKeyRelatedField(
        queryset=User.objects.all(), source='assignee', required=False, allow_null=True
    )
    project_id = serializers.PrimaryKeyRelatedField(
        queryset=Project.objects.all(), source='project'
    )

    class Meta:
        model = Task
        fields = ['id', 'title', 'description', 'status', 'priority', 'due_date',
                  'project_id', 'category_id', 'assignee_id', 'tags']
        read_only_fields = ['id']

    def validate_project_id(self, value):
        user = self.context['request'].user
        if not (value.owner == user or value.members.filter(pk=user.pk).exists() or user.is_staff):
            raise serializers.ValidationError('Нет доступа к этому проекту.')
        return value

    def create(self, validated_data):
        tags = validated_data.pop('tags', [])
        validated_data['created_by'] = self.context['request'].user
        task = super().create(validated_data)
        task.tags.set(tags)
        # Log creation
        HistoryLog.objects.create(
            user=self.context['request'].user,
            task=task,
            action='created',
            new_value={'title': task.title, 'project': task.project.title}
        )
        return task

    def update(self, instance, validated_data):
        # Track changes for history
        old_data = {}
        for field in ['title', 'description', 'status', 'priority', 'due_date', 'category', 'assignee']:
            old_data[field] = getattr(instance, field)

        tags = validated_data.pop('tags', None)
        task = super().update(instance, validated_data)

        if tags is not None:
            old_tags = set(instance.tags.values_list('id', flat=True))
            new_tags = set(t.id for t in tags)
            task.tags.set(tags)
            # Log tag changes
            user = self.context['request'].user
            for tag_id in new_tags - old_tags:
                tag = Tag.objects.get(pk=tag_id)
                HistoryLog.objects.create(user=user, task=task, action='tag_added',
                    new_value={'tag_id': tag_id, 'tag_name': tag.name})
            for tag_id in old_tags - new_tags:
                tag = Tag.objects.get(pk=tag_id)
                HistoryLog.objects.create(user=user, task=task, action='tag_removed',
                    old_value={'tag_id': tag_id, 'tag_name': tag.name})

        # Log field changes
        user = self.context['request'].user
        action_map = {
            'status': 'status_changed',
            'priority': 'priority_changed',
            'assignee': 'assignee_changed',
            'due_date': 'due_date_changed',
        }
        for field, action in action_map.items():
            old_val = old_data.get(field)
            new_val = getattr(task, field)
            if old_val != new_val:
                HistoryLog.objects.create(user=user, task=task, action=action,
                    old_value=str(old_val) if old_val else None,
                    new_value=str(new_val) if new_val else None)

        return task


# === Comment Serializers ===
class CommentSerializer(serializers.ModelSerializer):
    author = UserSerializer(read_only=True)
    task = serializers.PrimaryKeyRelatedField(queryset=Task.objects.all(), write_only=True)

    class Meta:
        model = Comment
        fields = ['id', 'task', 'author', 'text', 'created_at', 'updated_at']
        read_only_fields = ['id', 'author', 'created_at', 'updated_at']

    def create(self, validated_data):
        validated_data['author'] = self.context['request'].user
        comment = super().create(validated_data)
        HistoryLog.objects.create(
            user=self.context['request'].user,
            task=comment.task,
            action='comment_added',
            new_value={'comment_id': comment.id, 'text': comment.text[:100]}
        )
        return comment


# === HistoryLog Serializer ===
class HistoryLogSerializer(serializers.ModelSerializer):
    user = UserSerializer(read_only=True)
    task = TaskListSerializer(read_only=True)

    class Meta:
        model = HistoryLog
        fields = ['id', 'user', 'task', 'action', 'old_value', 'new_value', 'timestamp']