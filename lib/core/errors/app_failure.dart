/// Base type for recoverable application failures.
sealed class AppFailure implements Exception {
  const AppFailure({required this.message, this.cause});

  final String message;
  final Object? cause;

  String get code;

  @override
  String toString() => '$runtimeType($code): $message';
}

final class PermissionFailure extends AppFailure {
  const PermissionFailure({
    required super.message,
    super.cause,
    this.permission,
  });

  final String? permission;

  @override
  String get code => 'permission_denied';
}

final class SourceUnavailableFailure extends AppFailure {
  const SourceUnavailableFailure({required super.message, super.cause});

  @override
  String get code => 'source_unavailable';
}

final class MediaAccessFailure extends AppFailure {
  const MediaAccessFailure({required super.message, super.cause});

  @override
  String get code => 'media_access_failed';
}

final class NativeBridgeFailure extends AppFailure {
  const NativeBridgeFailure({
    required super.message,
    super.cause,
    this.nativeCode,
  });

  final String? nativeCode;

  @override
  String get code => 'native_bridge_failed';
}

final class DataFailure extends AppFailure {
  const DataFailure({required super.message, super.cause});

  @override
  String get code => 'data_failure';
}
