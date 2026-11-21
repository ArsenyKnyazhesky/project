using System.Threading.Tasks;
using TaskPlanner.Desktop.Models;

namespace TaskPlanner.Desktop.Services
{
    public interface IAuthService
    {
        event Action<bool> AuthenticationChanged;
        
        bool IsAuthenticated { get; }
        string? CurrentUserName { get; }
        Task InitializeAsync();
        Task<bool> LoginAsync(string username, string password);
        Task<bool> RegisterAsync(string username, string email, string firstName, string lastName, string password, string passwordConfirm);
        Task LogoutAsync();
        Task<bool> RefreshTokenAsync();
        Task<string?> GetValidAccessTokenAsync();
        Task<User?> GetCurrentUserAsync();
    }
}