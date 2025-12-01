# MediaPipe Face Landmarker Model

⚠️ **REQUIRED**: This folder MUST contain the MediaPipe Face Landmarker model file for face detection to work.

## Download the Model

1. **Download the model file directly:**
   - Direct download link: https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task
   - Or visit: https://developers.google.com/mediapipe/solutions/vision/face_landmarker

2. **Place the downloaded file:**
   - Save the downloaded file as `face_landmarker.task`
   - Place it in this `assets/` folder
   - Final path: `app/src/main/assets/face_landmarker.task`

3. **Verify the file:**
   - The file should be approximately 9-10 MB
   - After adding it, rebuild the app
   - Check Logcat for "Face Landmarker initialized successfully" message

## Current Status

❌ **Model file is MISSING** - Face detection is currently disabled.

Once you add the model file and rebuild, face detection will automatically work.

