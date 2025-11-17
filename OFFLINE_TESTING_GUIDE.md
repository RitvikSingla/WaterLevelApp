# Offline Submission Testing Guide

## Overview
This guide outlines how to test the newly implemented offline submission functionality for water readings and composite submissions (image + reading).

## What Was Implemented

### 1. Offline Queuing System
- **OfflineSyncManager**: Manages offline submission queue using Room database
- **CompositeSubmission**: Data class for composite image + reading submissions
- **SyncWorker**: Background worker that processes queued submissions when network is available

### 2. Repository Integration
- **WaterReadingRepositoryImpl**: Now checks network connectivity and enqueues readings when offline
- **CapturedImageRepository**: Now handles composite submissions with offline queuing
- **NetworkUtil**: Injectable utility class for network connectivity checks

### 3. Background Synchronization
- **SyncWorker**: Processes both water readings and composite submissions from the queue
- **Automatic retry**: Failed submissions remain in queue for retry
- **Success cleanup**: Successfully synced submissions are removed from queue

## Testing Scenarios

### Scenario 1: Offline Water Reading Submission
**Steps:**
1. Turn off device internet connection (WiFi + Mobile data)
2. Navigate to a monitoring site
3. Enter water level, flow, turbidity, temperature, and remarks
4. Submit the reading
5. **Expected Result**: Success message appears, reading is queued locally
6. Turn internet back on
7. **Expected Result**: Background sync automatically uploads the reading

### Scenario 2: Offline Composite Submission (Image + Reading)
**Steps:**
1. Turn off device internet connection
2. Navigate to a monitoring site
3. Take a photo of the water level gauge
4. Let ML processing complete (if applicable)
5. Fill in additional reading details
6. Submit the composite submission
7. **Expected Result**: Success message appears, submission is queued locally
8. Turn internet back on
9. **Expected Result**: Background sync uploads both image and reading data

### Scenario 3: Mixed Online/Offline Submissions
**Steps:**
1. Submit a reading while online (should work normally)
2. Turn off internet
3. Submit another reading (should queue locally)
4. Turn internet back on
5. Submit a third reading (should work normally)
6. **Expected Result**: All three readings appear in the system

### Scenario 4: Network Failure During Submission
**Steps:**
1. Start submitting a reading while online
2. Turn off internet during the submission process
3. **Expected Result**: Submission should be queued for offline sync
4. Turn internet back on
5. **Expected Result**: Background sync should complete the submission

## Verification Points

### Database Verification
- Check Room database for queued submissions when offline
- Verify submissions are removed after successful sync

### UI Verification
- Success messages should appear even when offline
- No error messages should appear for offline submissions
- Loading states should work correctly

### Background Sync Verification
- Check device logs for SyncWorker execution
- Verify submissions appear in Firebase after network restoration
- Confirm images are uploaded to Firebase Storage

## Key Implementation Details

### Network Detection
```kotlin
// In repositories, network is checked before submission
if (!networkUtil.isOnline()) {
    // Queue for offline sync
    offlineSyncManager.enqueueWaterReading(reading)
    return Result.success(Unit)
}
```

### Composite Submission Handling
```kotlin
// SyncWorker processes composite submissions
when (submission.type) {
    SubmissionType.COMPOSITE_IMAGE_AND_READING -> {
        capturedImageRepository.createWaterReadingFromImage(
            // ... parameters including readingId from payload
        )
    }
}
```

### Error Handling
- Network failures during online submission trigger offline queuing
- Failed sync attempts keep submissions in queue for retry
- Successful syncs remove submissions from queue

## Manual Testing Checklist

- [ ] Offline water reading submission works
- [ ] Offline composite submission works  
- [ ] Background sync processes queued items
- [ ] Success messages appear for offline submissions
- [ ] No data loss occurs during network transitions
- [ ] Multiple offline submissions are handled correctly
- [ ] Mixed online/offline scenarios work properly
- [ ] Error handling works for various failure modes

## Troubleshooting

### If submissions don't sync:
1. Check device logs for SyncWorker errors
2. Verify network connectivity is restored
3. Check Firebase console for uploaded data
4. Ensure WorkManager is properly initialized

### If offline queuing fails:
1. Verify Room database is accessible
2. Check OfflineSyncManager injection
3. Ensure NetworkUtil is working correctly
4. Verify repository integration is complete

## Next Steps
After manual testing confirms functionality:
1. Add comprehensive unit tests
2. Add integration tests for background sync
3. Add UI tests for offline scenarios
4. Consider adding user feedback for sync status