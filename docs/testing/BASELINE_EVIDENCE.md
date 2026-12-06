# Baseline test evidence

The supplied `SHIELD_Test_Status.txt` records historical verification for the submitted baseline. It reports 21 compiled backend checks, 19 Android JVM tests, and selected Android emulator walkthroughs. The backend suite was freshly rerun during the preparation audit and passed 21/21 under Node.js 22. The project setup documentation specifies Node.js 24, which should be used in CI.

The Android Gradle build was not freshly verified in the preparation environment because the Gradle 8.10.2 distribution could not be downloaded. The historical test record is not equivalent to a fresh run of all tests against the publication draft. Physical Android handset/OEM behavior and independent security certification remain unverified.
