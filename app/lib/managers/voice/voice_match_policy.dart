/// When Voice Match should open a Ground Control session for a turn.
///
/// Wake-word turns (a wake clip), replies Home Assistant asked for, and
/// conversation follow-ups always use Voice Match when it is enabled.
/// Push-to-talk / manual starts (`ks://voice`, vs_wake, remote buttons) have
/// no wake clip; [onManual] chooses whether Voice Match still runs for those.
bool voiceMatchApplies({
  required bool enabled,
  required bool onManual,
  required bool followup,
  required bool asked,
  required bool hasWakeClip,
}) {
  if (!enabled) return false;
  if (followup || asked || hasWakeClip) return true;
  return onManual;
}
