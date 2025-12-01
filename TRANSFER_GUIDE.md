# Guide: Transferring AdaptiveCopilot Project to Another Laptop

## Method 1: Copy Essential Files Only (Recommended)

### Files/Folders to COPY:
```
✅ app/src/                    (all source code, resources, assets)
✅ app/build.gradle.kts        (app-level build config)
✅ app/proguard-rules.pro      (ProGuard rules)
✅ build.gradle.kts            (project-level build config)
✅ settings.gradle.kts         (project settings)
✅ gradle.properties           (Gradle properties)
✅ gradle/                     (Gradle wrapper - entire folder)
✅ gradlew                     (Gradle wrapper script - Unix/Mac)
✅ gradlew.bat                 (Gradle wrapper script - Windows)
✅ .gitignore                  (if using Git)
```

### Files/Folders to EXCLUDE (will be regenerated):
```
❌ app/build/                  (build outputs - regenerated)
❌ .gradle/                    (Gradle cache - regenerated)
❌ .idea/                      (Android Studio settings - regenerated)
❌ local.properties            (machine-specific paths - regenerated)
❌ *.iml                       (IDE module files - regenerated)
❌ build/                      (project build folder - regenerated)
```

## Method 2: Using Git (Best Practice)

If you're using Git, this is the cleanest method:

1. **On Current Laptop:**
   ```bash
   # Make sure all changes are committed
   git add .
   git commit -m "Final commit before transfer"
   
   # Push to remote repository (GitHub, GitLab, etc.)
   git push origin main
   ```

2. **On New Laptop:**
   ```bash
   # Clone the repository
   git clone <your-repo-url>
   cd AdaptiveCopilot
   
   # Open in Android Studio
   ```

## Method 3: Manual Copy (Step-by-Step)

### Step 1: Prepare on Current Laptop

1. **Create a clean copy:**
   - Create a new folder: `AdaptiveCopilot_Clean`
   - Copy only the essential files listed above
   - OR use a compression tool (ZIP) and exclude build folders

2. **Transfer method options:**
   - **USB Drive:** Copy the folder to USB
   - **Cloud Storage:** Upload to Google Drive, Dropbox, OneDrive
   - **Network Transfer:** Use shared network folder
   - **Email:** If small enough (zip first)

### Step 2: Setup on New Laptop

1. **Install Prerequisites:**
   - ✅ Android Studio (latest version)
   - ✅ JDK (usually comes with Android Studio)
   - ✅ Android SDK (Android Studio will download)

2. **Copy Project:**
   - Extract/copy project to: `C:\Users\<YourName>\AndroidStudioProjects\AdaptiveCopilot`
   - (Or your preferred location)

3. **Open in Android Studio:**
   - Open Android Studio
   - Click "Open" or "File → Open"
   - Navigate to the project folder
   - Select the folder and click "OK"

4. **Let Android Studio Sync:**
   - Android Studio will automatically:
     - Download Gradle wrapper (if needed)
     - Sync project files
     - Download dependencies
     - Generate `.idea/` folder
     - Create `local.properties` with SDK path

5. **Verify Setup:**
   - Wait for "Gradle Sync" to complete (bottom status bar)
   - Check for any errors in "Build" tab
   - Try building: `Build → Make Project` (Ctrl+F9)

## Important Notes:

### ⚠️ Machine-Specific Files:
- `local.properties` - Contains SDK path (auto-generated on new machine)
- `.idea/` folder - IDE settings (auto-generated)
- Build folders - Will be regenerated on first build

### ✅ What's Preserved:
- All source code
- All resources (layouts, drawables, strings)
- Gradle configuration
- Dependencies (will be re-downloaded)
- Database schema (if using Room - data won't transfer, but schema will)

### 🔧 If You Encounter Issues:

1. **Gradle Sync Failed:**
   - File → Invalidate Caches → Invalidate and Restart
   - File → Sync Project with Gradle Files

2. **SDK Not Found:**
   - File → Project Structure → SDK Location
   - Set Android SDK location

3. **Dependencies Not Found:**
   - File → Sync Project with Gradle Files
   - Build → Clean Project
   - Build → Rebuild Project

4. **Build Errors:**
   - Check `local.properties` exists (auto-generated)
   - Verify Android SDK is installed
   - Check internet connection (for dependency downloads)

## Quick Transfer Checklist:

- [ ] Copy source code (`app/src/`)
- [ ] Copy Gradle files (`build.gradle.kts`, `settings.gradle.kts`, etc.)
- [ ] Copy Gradle wrapper (`gradle/` folder, `gradlew`, `gradlew.bat`)
- [ ] Copy `gradle.properties`
- [ ] Copy `.gitignore` (if using Git)
- [ ] Exclude `build/` folders
- [ ] Exclude `.gradle/` folder
- [ ] Exclude `.idea/` folder
- [ ] Exclude `local.properties`
- [ ] Install Android Studio on new laptop
- [ ] Open project in Android Studio
- [ ] Wait for Gradle sync
- [ ] Build and test

## Recommended: Use Git

For future transfers and collaboration, consider using Git:
- Easy to sync between machines
- Version control
- Backup in the cloud
- Easy to share with others

