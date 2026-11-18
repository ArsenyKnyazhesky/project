"""Forms for web views"""
from django import forms
from django.db import models
from django.contrib.auth.forms import UserCreationForm, AuthenticationForm
from django.contrib.auth import get_user_model
from .models import Category, Project, Task, Comment, Tag

User = get_user_model()


class BootstrapFormMixin:
    """Adds Bootstrap classes to form fields"""
    def __init__(self, *args, **kwargs):
        super().__init__(*args, **kwargs)
        for field_name, field in self.fields.items():
            if isinstance(field.widget, forms.CheckboxInput):
                field.widget.attrs.setdefault('class', 'form-check-input')
            elif isinstance(field.widget, forms.Select):
                field.widget.attrs.setdefault('class', 'form-select')
            elif isinstance(field.widget, forms.Textarea):
                field.widget.attrs.setdefault('class', 'form-control')
                field.widget.attrs.setdefault('rows', 3)
            else:
                field.widget.attrs.setdefault('class', 'form-control')


class RegisterForm(BootstrapFormMixin, UserCreationForm):
    email = forms.EmailField(required=True, label='Email')
    first_name = forms.CharField(max_length=30, required=False, label='Имя')
    last_name = forms.CharField(max_length=30, required=False, label='Фамилия')

    class Meta:
        model = User
        fields = ('username', 'email', 'first_name', 'last_name', 'password1', 'password2')

    def save(self, commit=True):
        user = super().save(commit=False)
        user.email = self.cleaned_data['email']
        user.first_name = self.cleaned_data['first_name']
        user.last_name = self.cleaned_data['last_name']
        if commit:
            user.save()
        return user


class LoginForm(BootstrapFormMixin, AuthenticationForm):
    pass


class CategoryForm(BootstrapFormMixin, forms.ModelForm):
    class Meta:
        model = Category
        fields = ['name', 'color']
        widgets = {
            'color': forms.TextInput(attrs={'type': 'color'}),
        }


class ProjectForm(BootstrapFormMixin, forms.ModelForm):
    members = forms.ModelMultipleChoiceField(
        queryset=User.objects.all(),
        required=False,
        widget=forms.SelectMultiple(attrs={'class': 'form-select', 'size': 5}),
        label='Участники'
    )

    class Meta:
        model = Project
        fields = ['title', 'description', 'members']
        widgets = {
            'description': forms.Textarea(attrs={'rows': 4}),
        }

    def __init__(self, *args, **kwargs):
        self.user = kwargs.pop('user', None)
        super().__init__(*args, **kwargs)
        if self.user:
            self.fields['members'].queryset = User.objects.exclude(pk=self.user.pk)

    def save(self, commit=True):
        project = super().save(commit=False)
        if self.user and not project.pk:
            project.owner = self.user
        if commit:
            project.save()
            self.save_m2m()
        return project


class TaskForm(BootstrapFormMixin, forms.ModelForm):
    tags = forms.ModelMultipleChoiceField(
        queryset=Tag.objects.all(),
        required=False,
        widget=forms.SelectMultiple(attrs={'class': 'form-select', 'size': 5}),
        label='Теги'
    )
    due_date = forms.DateTimeField(
        required=False,
        widget=forms.DateTimeInput(attrs={'type': 'datetime-local', 'class': 'form-control'}),
        label='Дедлайн',
        input_formats=['%Y-%m-%dT%H:%M']
    )

    class Meta:
        model = Task
        fields = ['title', 'description', 'status', 'priority', 'due_date', 'project', 'category', 'assignee', 'tags']
        widgets = {
            'description': forms.Textarea(attrs={'rows': 4}),
        }

    def __init__(self, *args, **kwargs):
        self.user = kwargs.pop('user', None)
        super().__init__(*args, **kwargs)
        if self.user:
            self.fields['project'].queryset = Project.objects.filter(
                models.Q(owner=self.user) | models.Q(members=self.user)
            ).distinct()
            self.fields['category'].queryset = Category.objects.filter(owner=self.user)
            self.fields['assignee'].queryset = User.objects.filter(
                models.Q(pk=self.user.pk) |
                models.Q(member_projects__in=self.fields['project'].queryset)
            ).distinct()

    def save(self, commit=True):
        task = super().save(commit=False)
        if self.user and not task.pk:
            task.created_by = self.user
        if commit:
            task.save()
            self.save_m2m()
        return task


class TaskFilterForm(BootstrapFormMixin, forms.Form):
    STATUS_CHOICES = [('', 'Все')] + Task.STATUS_CHOICES
    PRIORITY_CHOICES = [('', 'Все')] + Task.PRIORITY_CHOICES

    search = forms.CharField(required=False, label='Поиск', widget=forms.TextInput(attrs={'placeholder': 'Название, описание...'}))
    status = forms.ChoiceField(choices=STATUS_CHOICES, required=False, label='Статус')
    priority = forms.ChoiceField(choices=PRIORITY_CHOICES, required=False, label='Приоритет')
    project = forms.ModelChoiceField(queryset=Project.objects.none(), required=False, label='Проект')
    category = forms.ModelChoiceField(queryset=Category.objects.none(), required=False, label='Категория')
    assignee = forms.ModelChoiceField(queryset=User.objects.none(), required=False, label='Исполнитель')
    due_date_from = forms.DateField(required=False, label='Дедлайн от', widget=forms.DateInput(attrs={'type': 'date'}))
    due_date_to = forms.DateField(required=False, label='Дедлайн до', widget=forms.DateInput(attrs={'type': 'date'}))

    def __init__(self, *args, **kwargs):
        user = kwargs.pop('user', None)
        super().__init__(*args, **kwargs)
        if user:
            user_projects = Project.objects.filter(models.Q(owner=user) | models.Q(members=user)).distinct()
            self.fields['project'].queryset = user_projects
            self.fields['category'].queryset = Category.objects.filter(owner=user)
            self.fields['assignee'].queryset = User.objects.filter(
                models.Q(pk=user.pk) | models.Q(member_projects__in=user_projects)
            ).distinct()


class CommentForm(BootstrapFormMixin, forms.ModelForm):
    class Meta:
        model = Comment
        fields = ['text']
        widgets = {
            'text': forms.Textarea(attrs={'rows': 3, 'placeholder': 'Добавить комментарий...'}),
        }
        labels = {'text': ''}


class CSVImportForm(BootstrapFormMixin, forms.Form):
    IMPORT_TYPES = [
        ('tasks', 'Задачи'),
        ('categories', 'Категории'),
    ]
    import_type = forms.ChoiceField(choices=IMPORT_TYPES, label='Тип импорта')
    csv_file = forms.FileField(label='CSV файл', help_text='Кодировка UTF-8. Обязательные колонки для задач: title, project, status, priority')
    project = forms.ModelChoiceField(queryset=Project.objects.none(), required=False, label='Проект (для задач без project в CSV)')

    def __init__(self, *args, **kwargs):
        user = kwargs.pop('user', None)
        super().__init__(*args, **kwargs)
        if user:
            self.fields['project'].queryset = Project.objects.filter(owner=user)