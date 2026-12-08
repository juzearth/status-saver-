import 'package:flutter/services.dart';

/// Native Android updates delivered while the Flutter engine is listening.
/// WorkManager may run while the app process is stopped, in which case these
/// live events are not delivered; query native state again when the app resumes.
class NativeEvents {
  NativeEvents({EventChannel? eventChannel})
    : _channel = eventChannel ?? const EventChannel(_channelName);

  static const String _channelName = 'com.juzearth.status_saver/events';
  final EventChannel _channel;
  Stream<NativeStatusEvent>? _events;

  Stream<NativeStatusEvent> get stream =>
      _events ??= _channel.receiveBroadcastStream().map((dynamic event) {
        if (event is! Map<Object?, Object?>) {
          return const NativeStatusEvent(type: NativeEventType.unknown);
        }
        final rawType = event['type'];
        final rawPayload = event['payload'];
        return NativeStatusEvent(
          type: NativeEventType.fromName(rawType is String ? rawType : null),
          payload: rawPayload is Map<Object?, Object?>
              ? Map<String, Object?>.fromEntries(
                  rawPayload.entries
                      .where((entry) => entry.key is String)
                      .map((entry) => MapEntry(entry.key! as String, entry.value)),
                )
              : const {},
        );
      });
}

enum NativeEventType {
  scanStarted,
  scanCompleted,
  sourceAccessChanged,
  monitoringStateChanged,
  notificationPermissionChanged,
  error,
  unknown;

  static NativeEventType fromName(String? name) => switch (name) {
    'scanStarted' => NativeEventType.scanStarted,
    'scanCompleted' => NativeEventType.scanCompleted,
    'sourceAccessChanged' => NativeEventType.sourceAccessChanged,
    'monitoringStateChanged' => NativeEventType.monitoringStateChanged,
    'notificationPermissionChanged' => NativeEventType.notificationPermissionChanged,
    'error' => NativeEventType.error,
    _ => NativeEventType.unknown,
  };
}

class NativeStatusEvent {
  const NativeStatusEvent({required this.type, this.payload = const {}});

  final NativeEventType type;
  final Map<String, Object?> payload;

  int? get count => _intValue(payload['count']);
  int? get newCount => _intValue(payload['newCount']);
  bool? get granted => payload['granted'] as bool?;
  String? get message => payload['message'] as String?;

  static int? _intValue(Object? value) => switch (value) {
    int number => number,
    num number => number.toInt(),
    _ => null,
  };
}
