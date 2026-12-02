#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
javac -d "$out" app/src/main/java/com/jbatomic/phone/ShieldRules.java tests/ShieldRulesTest.java app/src/main/java/com/jbatomic/phone/DialSearch.java tests/DialSearchTest.java app/src/main/java/com/jbatomic/phone/AudioCycle.java tests/AudioCycleTest.java app/src/main/java/com/jbatomic/phone/PublicNumbers.java tests/PublicNumbersTest.java app/src/main/java/com/jbatomic/phone/SoundWave.java tests/SoundWaveTest.java app/src/main/java/com/jbatomic/phone/PcmTelephone.java tests/PcmTelephoneTest.java app/src/main/java/com/jbatomic/phone/RecentCalls.java tests/RecentCallsTest.java app/src/main/java/com/jbatomic/phone/ContactBook.java tests/ContactShieldTest.java app/src/main/java/com/jbatomic/phone/CallerReputation.java tests/CallerReputationTest.java app/src/main/java/com/jbatomic/phone/CaptureWav.java tests/CaptureWavTest.java app/src/main/java/com/jbatomic/phone/RecordingNames.java tests/RecordingNamesTest.java app/src/main/java/com/jbatomic/phone/CallerNames.java tests/CallerNamesTest.java app/src/main/java/com/jbatomic/phone/CallStatistics.java tests/CallStatisticsTest.java app/src/main/java/com/jbatomic/phone/PhoneReadiness.java tests/PhoneReadinessTest.java app/src/main/java/com/jbatomic/phone/LatestSoundWorker.java tests/LatestSoundWorkerTest.java app/src/main/java/com/jbatomic/phone/ShieldRanges.java tests/ShieldRangesTest.java
java -cp "$out" ShieldRulesTest

java -cp "$out" com.jbatomic.phone.DialSearchTest

java -cp "$out" com.jbatomic.phone.AudioCycleTest

java -cp "$out" com.jbatomic.phone.PublicNumbersTest

java -cp "$out" com.jbatomic.phone.SoundWaveTest

java -cp "$out" com.jbatomic.phone.PcmTelephoneTest

java -cp "$out" com.jbatomic.phone.RecentCallsTest

java -cp "$out" com.jbatomic.phone.ContactShieldTest

java -cp "$out" com.jbatomic.phone.CallerReputationTest

java -cp "$out" com.jbatomic.phone.CaptureWavTest

java -cp "$out" com.jbatomic.phone.RecordingNamesTest

java -cp "$out" com.jbatomic.phone.CallerNamesTest

java -cp "$out" com.jbatomic.phone.CallStatisticsTest

java -cp "$out" com.jbatomic.phone.PhoneReadinessTest

java -cp "$out" com.jbatomic.phone.LatestSoundWorkerTest

java -cp "$out" com.jbatomic.phone.ShieldRangesTest
