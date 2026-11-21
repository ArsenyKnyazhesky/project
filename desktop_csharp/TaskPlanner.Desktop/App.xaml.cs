using System;
using System.IO;
using System.Net.Http;
using System.Threading.Tasks;
using System.Windows;
using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;
using Serilog;
using TaskPlanner.Desktop.Services;
using TaskPlanner.Desktop.ViewModels;
using TaskPlanner.Desktop.Views;

namespace TaskPlanner.Desktop
{
    public partial class App : Application
    {
        private IHost? _host;

        protected override async void OnStartup(StartupEventArgs e)
        {
            base.OnStartup(e);

            try
            {
                // Configure Serilog
                var logPath = Environment.ExpandEnvironmentVariables("%APPDATA%\\TaskPlanner\\logs\\taskplanner-.log");
                var logDir = Path.GetDirectoryName(logPath);
                if (!string.IsNullOrEmpty(logDir) && !Directory.Exists(logDir))
                    Directory.CreateDirectory(logDir);

                Log.Logger = new LoggerConfiguration()
                    .MinimumLevel.Debug()
                    .WriteTo.File(logPath, rollingInterval: RollingInterval.Day, retainedFileCountLimit: 30)
                    .WriteTo.Debug()
                    .WriteTo.Console()
                    .CreateLogger();

                // Build Host
                _host = Host.CreateDefaultBuilder()
                    .ConfigureAppConfiguration((context, config) =>
                    {
                        config.SetBasePath(AppContext.BaseDirectory)
                              .AddJsonFile("appsettings.json", optional: false, reloadOnChange: true)
                              .AddJsonFile($"appsettings.{context.HostingEnvironment.EnvironmentName}.json", optional: true, reloadOnChange: true)
                              .AddEnvironmentVariables();
                    })
                    .ConfigureServices((context, services) =>
                    {
                        // Configuration
                        services.Configure<ApiSettings>(context.Configuration.GetSection("ApiSettings"));
                        services.Configure<AuthSettings>(context.Configuration.GetSection("AuthSettings"));
                        services.Configure<SyncSettings>(context.Configuration.GetSection("SyncSettings"));
                        services.Configure<ExportSettings>(context.Configuration.GetSection("ExportSettings"));

                        // HttpClient: настраиваем BaseAddress явно, чтобы не было циклической
                        // зависимости ApiClient <-> IAuthService (она решается отложенно).
                        services.AddSingleton(_ =>
                        {
                            var apiSettings = context.Configuration.GetSection("ApiSettings").Get<ApiSettings>() ?? new ApiSettings();
                            return new HttpClient
                            {
                                BaseAddress = new Uri(apiSettings.BaseUrl),
                                Timeout = TimeSpan.FromSeconds(apiSettings.TimeoutSeconds)
                            };
                        });

                        // Services
                        services.AddSingleton<IAuthService, AuthService>();
                        services.AddSingleton<ApiClient>();
                        services.AddSingleton<ReportService>();
                        services.AddSingleton<HistoryLogger>();

                        // ViewModels
                        services.AddTransient<MainViewModel>();
                        services.AddTransient<TasksViewModel>();
                        services.AddTransient<CategoriesViewModel>();
                        services.AddTransient<ProjectsViewModel>();
                        services.AddTransient<HistoryViewModel>();
                        services.AddTransient<ReportsViewModel>();
                        services.AddTransient<LoginViewModel>();

                        // Views
                        services.AddTransient<MainWindow>();
                        services.AddTransient<TaskView>();
                        services.AddTransient<CategoryView>();
                        services.AddTransient<ProjectView>();
                        services.AddTransient<HistoryView>();
                        services.AddTransient<ReportsView>();
                        services.AddTransient<LoginView>();
                    })
                    .ConfigureLogging(logging =>
                    {
                        logging.ClearProviders();
                        logging.AddSerilog(Log.Logger, dispose: false);
                    })
                    .Build();

                await _host.StartAsync();

                // Восстанавливаем сохранённый токен до создания окна, чтобы
                // MainViewModel сразу получил корректное состояние.
                await _host.Services.GetRequiredService<IAuthService>().InitializeAsync();

                var mainWindow = _host.Services.GetRequiredService<MainWindow>();
                mainWindow.Show();
            }
            catch (Exception ex)
            {
                Log.Fatal(ex, "Failed to start TaskPlanner Desktop");
                MessageBox.Show($"Ошибка запуска: {ex.Message}", "TaskPlanner", MessageBoxButton.OK, MessageBoxImage.Error);
                Shutdown(1);
            }
        }

        protected override async void OnExit(ExitEventArgs e)
        {
            if (_host != null)
            {
                await _host.StopAsync(TimeSpan.FromSeconds(5));
                _host.Dispose();
            }
            Log.CloseAndFlush();
            base.OnExit(e);
        }
    }

    // Configuration POCOs
    public class ApiSettings
    {
        public string BaseUrl { get; set; } = "http://127.0.0.1:8000/";
        public int TimeoutSeconds { get; set; } = 30;
    }

    public class AuthSettings
    {
        public string TokenStoragePath { get; set; } = "%APPDATA%\\TaskPlanner\\tokens.json";
        public bool AutoRefreshToken { get; set; } = true;
        public int RefreshThresholdMinutes { get; set; } = 5;
    }

    public class SyncSettings
    {
        public int AutoSyncIntervalMinutes { get; set; } = 15;
        public int BatchSize { get; set; } = 50;
        public int MaxRetries { get; set; } = 3;
    }

    public class ExportSettings
    {
        public string DefaultExportPath { get; set; } = "%USERPROFILE%\\Documents\\TaskPlanner Exports";
        public string ExcelTemplatePath { get; set; } = "";
    }
}
