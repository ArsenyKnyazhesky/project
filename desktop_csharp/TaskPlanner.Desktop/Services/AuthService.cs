using System;
using System.IO;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Threading.Tasks;
using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.Logging;
using TaskPlanner.Desktop.Models;

namespace TaskPlanner.Desktop.Services
{
    public class AuthService : IAuthService
    {
        private readonly ApiClient _apiClient;
        private readonly IConfiguration _configuration;
        private readonly ILogger<AuthService> _logger;
        private readonly string _tokenFilePath;
        
        private TokenData? _tokenData;
        private User? _currentUser;
        private readonly int _refreshThresholdMinutes;

        public event Action<bool>? AuthenticationChanged;

        public bool IsAuthenticated => _tokenData != null && !IsTokenExpired();
        public string? CurrentUserName => _currentUser?.Username;

        public AuthService(ApiClient apiClient, IConfiguration configuration, ILogger<AuthService> logger)
        {
            _apiClient = apiClient;
            _configuration = configuration;
            _logger = logger;

            var path = _configuration["AuthSettings:TokenStoragePath"] ?? "%APPDATA%\\TaskPlanner\\tokens.json";
            _tokenFilePath = Environment.ExpandEnvironmentVariables(path);
            _refreshThresholdMinutes = _configuration.GetValue<int>("AuthSettings:RefreshThresholdMinutes", 5);
        }

        // Вызывается при запуске приложения, после того как DI-контейнер полностью построен.
        public Task InitializeAsync() => LoadTokensAsync();

        public async Task<bool> LoginAsync(string username, string password)
        {
            try
            {
                var tokenResponse = await _apiClient.LoginAsync(username, password);
                _tokenData = new TokenData
                {
                    AccessToken = tokenResponse.Access,
                    RefreshToken = tokenResponse.Refresh,
                    ExpiresAt = GetTokenExpiry(tokenResponse.Access) ?? DateTime.UtcNow.AddMinutes(5)
                };
                
                await SaveTokensAsync();
                await LoadCurrentUserAsync();
                
                AuthenticationChanged?.Invoke(true);
                _logger.LogInformation("User {Username} logged in successfully", username);
                return true;
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "Login failed for user {Username}", username);
                AuthenticationChanged?.Invoke(false);
                return false;
            }
        }

        public async Task<bool> RegisterAsync(string username, string email, string firstName, string lastName, string password, string passwordConfirm)
        {
            try
            {
                var request = new UserRegisterRequest
                {
                    Username = username,
                    Email = email,
                    FirstName = firstName,
                    LastName = lastName,
                    Password = password,
                    PasswordConfirm = passwordConfirm
                };

                var user = await _apiClient.RegisterAsync(request);
                
                // Автоматический вход после регистрации
                return await LoginAsync(username, password);
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "Registration failed for user {Username}", username);
                return false;
            }
        }

        public async Task LogoutAsync()
        {
            _tokenData = null;
            _currentUser = null;
            await ClearTokensAsync();
            AuthenticationChanged?.Invoke(false);
            _logger.LogInformation("User logged out");
        }

        public async Task<bool> RefreshTokenAsync()
        {
            if (_tokenData == null || string.IsNullOrEmpty(_tokenData.RefreshToken))
            {
                _logger.LogWarning("No refresh token available");
                return false;
            }

            try
            {
                var tokenResponse = await _apiClient.RefreshTokenAsync(_tokenData.RefreshToken);
                _tokenData.AccessToken = tokenResponse.Access;
                _tokenData.RefreshToken = tokenResponse.Refresh;
                _tokenData.ExpiresAt = GetTokenExpiry(tokenResponse.Access) ?? DateTime.UtcNow.AddMinutes(5);

                await SaveTokensAsync();
                _logger.LogDebug("Token refreshed successfully");
                return true;
            }
            catch (Exception ex)
            {
                // Не вызываем LogoutAsync отсюда: refresh может идти внутри уже
                // выполняющегося запроса ApiClient, и это приведёт к рекурсии.
                _logger.LogError(ex, "Token refresh failed");
                return false;
            }
        }

        public async Task<string?> GetValidAccessTokenAsync()
        {
            if (_tokenData == null)
                return null;

            if (IsTokenExpired())
            {
                var refreshed = await RefreshTokenAsync();
                if (!refreshed)
                    return null;
            }

            return _tokenData.AccessToken;
        }

        public async Task<User?> GetCurrentUserAsync()
        {
            if (_currentUser != null)
                return _currentUser;

            await LoadCurrentUserAsync();
            return _currentUser;
        }

        private async Task LoadCurrentUserAsync()
        {
            try
            {
                _currentUser = await _apiClient.GetCurrentUserAsync();
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "Failed to load current user");
                _currentUser = null;
            }
        }

        private bool IsTokenExpired()
        {
            return _tokenData?.ExpiresAt <= DateTime.UtcNow.AddMinutes(_refreshThresholdMinutes);
        }

        private static DateTime? GetTokenExpiry(string jwt)
        {
            try
            {
                var parts = jwt.Split('.');
                if (parts.Length < 2) return null;
                var payload = parts[1].Replace('-', '+').Replace('_', '/');
                payload = payload.PadRight(payload.Length + (4 - payload.Length % 4) % 4, '=');
                using var json = JsonDocument.Parse(Convert.FromBase64String(payload));
                if (json.RootElement.TryGetProperty("exp", out var exp) && exp.TryGetInt64(out var seconds))
                    return DateTimeOffset.FromUnixTimeSeconds(seconds).UtcDateTime;
            }
            catch (Exception)
            {
                // Невалидный токен — используем запасное время жизни.
            }
            return null;
        }

        private async Task LoadTokensAsync()
        {
            try
            {
                if (!File.Exists(_tokenFilePath))
                    return;

                var encryptedJson = await File.ReadAllTextAsync(_tokenFilePath);
                var json = Decrypt(encryptedJson);
                _tokenData = JsonSerializer.Deserialize<TokenData>(json);
                
                if (_tokenData != null && IsTokenExpired() && !string.IsNullOrEmpty(_tokenData.RefreshToken))
                {
                    if (!await RefreshTokenAsync())
                        _tokenData = null;
                }

                if (_tokenData != null)
                {
                    await LoadCurrentUserAsync();
                    AuthenticationChanged?.Invoke(true);
                }
                else
                {
                    _tokenData = null;
                }
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "Failed to load tokens");
                _tokenData = null;
            }
        }

        private async Task SaveTokensAsync()
        {
            try
            {
                var directory = Path.GetDirectoryName(_tokenFilePath);
                if (!string.IsNullOrEmpty(directory) && !Directory.Exists(directory))
                {
                    Directory.CreateDirectory(directory);
                }

                var json = JsonSerializer.Serialize(_tokenData);
                var encrypted = Encrypt(json);
                await File.WriteAllTextAsync(_tokenFilePath, encrypted);
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "Failed to save tokens");
            }
        }

        private async Task ClearTokensAsync()
        {
            try
            {
                if (File.Exists(_tokenFilePath))
                {
                    File.Delete(_tokenFilePath);
                }
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "Failed to clear tokens");
            }
        }

        // DPAPI encryption for Windows
        private string Encrypt(string plainText)
        {
            var data = Encoding.UTF8.GetBytes(plainText);
            var encrypted = ProtectedData.Protect(data, null, DataProtectionScope.CurrentUser);
            return Convert.ToBase64String(encrypted);
        }

        private string Decrypt(string encryptedText)
        {
            var encrypted = Convert.FromBase64String(encryptedText);
            var data = ProtectedData.Unprotect(encrypted, null, DataProtectionScope.CurrentUser);
            return Encoding.UTF8.GetString(data);
        }

        private class TokenData
        {
            public string AccessToken { get; set; } = "";
            public string RefreshToken { get; set; } = "";
            public DateTime ExpiresAt { get; set; }
        }
    }
}