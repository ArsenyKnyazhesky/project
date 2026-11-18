"""Custom template tags and filters"""
from django import template
from django.utils.http import urlencode

register = template.Library()


@register.filter
def get_item(dictionary, key):
    """Get dict item by key in template"""
    return dictionary.get(key)


@register.filter
def sub(value, arg):
    """Subtract arg from value"""
    try:
        return value - arg
    except (ValueError, TypeError):
        return ''


@register.filter
def mul(value, arg):
    """Multiply value by arg"""
    try:
        return value * arg
    except (ValueError, TypeError):
        return ''


@register.simple_tag
def status_color(status):
    """Return Bootstrap color class for task status"""
    colors = {
        'todo': 'secondary',
        'in_progress': 'primary',
        'done': 'success',
        'archived': 'dark',
    }
    return colors.get(status, 'secondary')


@register.simple_tag
def priority_color(priority):
    """Return Bootstrap color class for task priority"""
    colors = {
        'low': 'success',
        'medium': 'warning',
        'high': 'danger',
    }
    return colors.get(priority, 'secondary')


@register.simple_tag(takes_context=True)
def querystring(context, **kwargs):
    """Generate URL with updated query parameters"""
    request = context['request']
    query_params = request.GET.copy()
    for key, value in kwargs.items():
        if value is None or value == '':
            query_params.pop(key, None)
        else:
            query_params[key] = value
    return '?' + urlencode(query_params)


@register.inclusion_tag('includes/_task_card.html')
def render_task_card(task, show_project=True):
    """Render task card template"""
    return {'task': task, 'show_project': show_project}