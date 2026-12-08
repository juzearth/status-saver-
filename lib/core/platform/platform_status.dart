/// Serializable information returned by the native Android SAF bridge.
class DiscoveredStatus {
  const DiscoveredStatus({
    required this.id,
    required this.fileName,
    required this.fileUri,
    required this.mediaType,
    required this.fileSize,
    required this.dateModified,
    this.mimeType,
    this.sourceType = 'saf',
  });

  final String id;
  final String fileName;
  final String fileUri;
  final StatusMediaType mediaType;
  final int fileSize;
  final DateTime? dateModified;
  final String? mimeType;
  final String sourceType;

  factory DiscoveredStatus.fromPlatform(Object? value) {
    if (value is! Map<Object?, Object?>) {
      throw const FormatException('Native status item was not a map.');
    }
    final id = value['id'];
    final fileName = value['fileName'];
    final fileUri = value['fileUri'];
    final rawType = value['mediaType'];
    if (id is! String || fileName is! String || fileUri is! String || rawType is! String) {
      throw const FormatException('Native status item is missing required fields.');
    }
    final rawModified = _asInt(value['dateModified']);
    return DiscoveredStatus(
      id: id,
      fileName: fileName,
      fileUri: fileUri,
      mediaType: StatusMediaType.fromName(rawType),
      fileSize: _asInt(value['fileSize']) ?? 0,
      dateModified: rawModified == null || rawModified <= 0
          ? null
          : DateTime.fromMillisecondsSinceEpoch(rawModified),
      mimeType: value['mimeType'] as String?,
      sourceType: value['sourceType'] as String? ?? 'saf',
    );
  }

  static int? _asInt(Object? value) => switch (value) {
    int number => number,
    num number => number.toInt(),
    _ => null,
  };
}

enum StatusMediaType {
  image,
  video,
  unknown;

  static StatusMediaType fromName(String name) => switch (name) {
    'image' => StatusMediaType.image,
    'video' => StatusMediaType.video,
    _ => StatusMediaType.unknown,
  };
}

class SelectedStatusDirectory {
  const SelectedStatusDirectory({required this.uri, required this.name});

  /// Opaque SAF content URI. Flutter should pass it back to native APIs, not
  /// interpret it as a local filesystem path.
  final String uri;
  final String name;
}

enum MonitoringState {
  initializing,
  active,
  paused,
  permissionRequired,
  sourceUnavailable,
  error;

  static MonitoringState fromName(String? name) => switch (name) {
    'INITIALIZING' => MonitoringState.initializing,
    'ACTIVE' => MonitoringState.active,
    'PAUSED' => MonitoringState.paused,
    'PERMISSION_REQUIRED' => MonitoringState.permissionRequired,
    'SOURCE_UNAVAILABLE' => MonitoringState.sourceUnavailable,
    'ERROR' => MonitoringState.error,
    _ => MonitoringState.error,
  };
}

class MonitoringSnapshot {
  const MonitoringSnapshot({
    required this.state,
    required this.sourceSelected,
    required this.notificationPermission,
    this.lastScanTime,
  });

  final MonitoringState state;
  final bool sourceSelected;
  final bool notificationPermission;
  final DateTime? lastScanTime;

  factory MonitoringSnapshot.fromPlatform(Map<Object?, Object?> value) {
    final lastScan = DiscoveredStatus._asInt(value['lastScanTime']);
    return MonitoringSnapshot(
      state: MonitoringState.fromName(value['state'] as String?),
      sourceSelected: value['sourceSelected'] as bool? ?? false,
      notificationPermission: value['notificationPermission'] as bool? ?? false,
      lastScanTime: lastScan == null || lastScan <= 0
          ? null
          : DateTime.fromMillisecondsSinceEpoch(lastScan),
    );
  }
}
