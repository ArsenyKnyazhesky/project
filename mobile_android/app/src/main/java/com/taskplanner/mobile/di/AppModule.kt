package com.taskplanner.mobile.di

import com.taskplanner.mobile.data.local.*
import com.taskplanner.mobile.data.remote.*
import com.taskplanner.mobile.data.repository.*
import com.taskplanner.mobile.ui.MainViewModel
import com.taskplanner.mobile.ui.auth.LoginViewModel
import com.taskplanner.mobile.ui.profile.ProfileViewModel
import com.taskplanner.mobile.ui.projects.ProjectEditViewModel
import com.taskplanner.mobile.ui.projects.ProjectsViewModel
import com.taskplanner.mobile.ui.search.SearchViewModel
import com.taskplanner.mobile.ui.summary.SummaryViewModel
import com.taskplanner.mobile.ui.tasks.TaskDetailViewModel
import com.taskplanner.mobile.ui.tasks.TaskEditViewModel
import com.taskplanner.mobile.ui.tasks.TasksViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val AppModule = module {
    // Database
    single { AppDatabase.getInstance(androidContext()) }

    // DAOs
    single { get<AppDatabase>().taskDao() }
    single { get<AppDatabase>().categoryDao() }
    single { get<AppDatabase>().projectDao() }
    single { get<AppDatabase>().userDao() }
    single { get<AppDatabase>().tagDao() }
    single { get<AppDatabase>().commentDao() }
    single { get<AppDatabase>().historyLogDao() }
    single { get<AppDatabase>().syncQueueDao() }

    // Network
    single { NetworkModule.provideMoshi() }
    single { NetworkModule.provideLoggingInterceptor() }
    single { AuthInterceptor(get()) }
    single { NetworkModule.provideOkHttpClient(get(), get()) }
    single { NetworkModule.provideRetrofit(get(), get()) }
    single { NetworkModule.provideApiService(get()) }

    // Token Storage
    single { TokenStorage(androidContext()) }

    // Repositories
    single { TaskRepository(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    single { CategoryRepository(get(), get(), get(), get()) }
    single { ProjectRepository(get(), get(), get(), get(), get()) }
    single { UserRepository(get(), get(), get()) }

    // ViewModels
    viewModel { LoginViewModel(get(), get(), get()) }
    viewModel { TasksViewModel(get(), get(), get(), get()) }
    viewModel { TaskDetailViewModel(get(), get()) }
    viewModel { TaskEditViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { ProjectsViewModel(get(), get(), get()) }
    viewModel { ProjectEditViewModel(get(), get()) }
    viewModel { SearchViewModel(get()) }
    viewModel { SummaryViewModel(get()) }
    viewModel { ProfileViewModel(get(), get()) }
    viewModel { MainViewModel(get(), get()) }
}