# Android integration notes — NutriFit (MVVM Architecture)

## Architecture Overview

The app follows strict MVVM with a layered package structure:

```
data/
  local/        — Room database (UserEntity, UserDao, AppDatabase)
  remote/       — Retrofit (ApiService, RetrofitClient)
  repository/   — AuthRepository, ProfileRepository, NutritionRepository
  NetworkResult.kt  — sealed Success/Error/Loading wrapper
  ResponseParser.kt — extension functions: toResult(), toUnitResult(), str()

ui/
  ViewModelFactory.kt    — generic factory for all ViewModels
  auth/AuthViewModel.kt  — login, register, logout, forgot/reset password
  profile/ProfileViewModel.kt — get/update/delete profile
  home/HomeViewModel.kt  — dashboard: calories, macros, BMI, water, tip
```

## Session Management (I.2 / II.2)

After a successful login, `AuthRepository` persists a `UserEntity` row in Room.
`MainActivity` observes `authViewModel.authenticatedUser` (LiveData<UserEntity?>):
- Non-null → route directly to `HomeActivity` (user stays logged in across restarts)
- Null → show the login screen

Logout clears the Room row, triggering the LiveData → login screen shown automatically.

## API Endpoints Used

| Method | Endpoint | Used in |
|--------|----------|---------|
| POST | `/api/auth/register` | AuthRepository.register |
| POST | `/api/auth/login`    | AuthRepository.login |
| POST | `/api/auth/logout`   | AuthRepository.logout |
| GET  | `/api/clients/profil` | ProfileRepository.getProfile |
| PUT  | `/api/clients/profil` | ProfileRepository.updateProfile |
| DELETE | `/api/clients/profil` | ProfileRepository.deleteAccount |
| POST | `/api/auth/forgot-password` | AuthRepository.forgotPassword |
| POST | `/api/auth/reset-password`  | AuthRepository.resetPassword |

Backend target: `http://10.0.2.2:8081/` (emulator). Replace with LAN IP for physical device.

## Advanced Business Features (NutritionRepository)

- **Daily calorie goal**: Mifflin-St Jeor BMR × activity multiplier (varies by objective)
- **Macro breakdown**: Carbs / Protein / Fat split in grams based on objective ratios
- **BMI**: weight / height² with French category labels
- **Personalised water goal**: 35 ml/kg, minimum 8 glasses
- **Daily tip**: motivational message keyed on user objective
- **Calorie tracking**: in-session consumed vs remaining, MediatorLiveData computed field

## Known Backend Limitations

1. `GET /api/clients/profil` returns 404 on the supplied backend — `ProfileRepository` falls back to the Room cache silently.
2. `PUT /api/clients/profil` fails with "Objectif invalide" on the backend (enum case mismatch) — `ProfileActivity` shows an explicit message without crashing.
3. `DELETE /api/clients/profil` may not exist on the backend — `ProfileRepository` handles 404 gracefully.
