import 'package:flutter_test/flutter_test.dart';
import 'package:kiosk_satellite/managers/voice/voice_match_policy.dart';

void main() {
  group('voiceMatchApplies', () {
    test('off when Voice Match is disabled', () {
      expect(
        voiceMatchApplies(
          enabled: false,
          onManual: true,
          followup: false,
          asked: false,
          hasWakeClip: true,
        ),
        isFalse,
      );
    });

    test('wake-word turns keep Voice Match even when on_manual is off', () {
      expect(
        voiceMatchApplies(
          enabled: true,
          onManual: false,
          followup: false,
          asked: false,
          hasWakeClip: true,
        ),
        isTrue,
      );
    });

    test('manual / push-to-talk skips when on_manual is off', () {
      expect(
        voiceMatchApplies(
          enabled: true,
          onManual: false,
          followup: false,
          asked: false,
          hasWakeClip: false,
        ),
        isFalse,
      );
    });

    test('manual / push-to-talk keeps Voice Match when on_manual is on', () {
      expect(
        voiceMatchApplies(
          enabled: true,
          onManual: true,
          followup: false,
          asked: false,
          hasWakeClip: false,
        ),
        isTrue,
      );
    });

    test('HA questions keep Voice Match when on_manual is off', () {
      expect(
        voiceMatchApplies(
          enabled: true,
          onManual: false,
          followup: false,
          asked: true,
          hasWakeClip: false,
        ),
        isTrue,
      );
    });

    test('follow-ups keep Voice Match when on_manual is off', () {
      expect(
        voiceMatchApplies(
          enabled: true,
          onManual: false,
          followup: true,
          asked: false,
          hasWakeClip: false,
        ),
        isTrue,
      );
    });
  });
}
