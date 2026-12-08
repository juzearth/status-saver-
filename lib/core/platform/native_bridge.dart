import 'package:flutter/services.dart';

import '../errors/app_failure.dart';
import 'platform_status.dart';

/// Typed Flutter boundary for the Android Status Saver method channel.
///
/// Widgets and feature repositories should depend on this client instead of
/// invoking [MethodChannel] directly.
class NativeBridge {
  NativeBridge({MethodChannel? methodChannel})
    : _channel = methodChannel ?? const MethodChannel(_channelName);

  static const String _channelName = 'com.juzearth.status_saver/methods';
  final MethodChannel _channel;

  Future<SelectedStatusDirectory?> selectStatusDirectory() async {
    final result = await _invoke<Map<Object?, Object?>>('selectStatusDirectory');
    if (result == null) return null;

    final uri = result['uri'];
    if (uri is! String || uri.isEmpty) {
      throw const NativeBridgeFailure(
        message: 'Android returned an invalid selected-folder result.',
        nativeCode: 'invalid_response',
      );
    }
    return SelectedStatusDirectory(
      uri: uri,
      name: result['name'] is String ? result['name']! as String : 'Selected folder',
    );
  }

  /// Scans the authorized source immediately and returns metadata for files
  /// actually enumerated by Android. It does not schedule background work.
  Future<List<DiscoveredStatus>> scanStatuses() async {
    final result = await _invoke<List<Object?>>('scanStatuses');
    if (result == null) return const [];
    return result.map(DiscoveredStatus.fromPlatform).toList(growable: false);
  }

  /// Enqueues a best-effort one-time WorkManager scan. Completion is not
  /// synchronous; listen to [NativeEvents] only while the app process is alive.
  Future<void> triggerManualScan() => _invoke<void>('triggerManualScan');

  Future<MonitoringSnapshot> getMonitoringStatus() async {
    final result = await _invoke<Map<Object?, Object?>>('getMonitoringStatus');
    if (result == null) {
      throw const NativeBridgeFailure(
        message: 'Android returned no monitoring status.',
        nativeCode: 'invalid_response',
      );
    }
    return MonitoringSnapshot.fromPlatform(result);
  }

  Future<DateTime?> getLastScanTime() async {
    final value = await _invoke<int>('getLastScanTime');
    if (value == null || value <= 0) return null;
    return DateTime.fromMillisecondsSinceEpoch(value);
  }

  Future<void> startMonitoring() => _invoke<void>('startMonitoring');
  Future<void> stopMonitoring() => _invoke<void>('stopMonitoring');
  Future<void> pauseMonitoring() => _invoke<void>('pauseMonitoring');
  Future<void> resumeMonitoring() => _invoke<void>('resumeMonitoring');

  Future<bool> canPostNotifications() async =>
      await _invoke<bool>('canPostNotifications') ?? false;

  /// Opens Android's runtime permission dialog on API 33+. The returned value
  /// means the request was launched; query [canPostNotifications] afterward to
  /// learn the user's actual decision.
  Future<void> requestNotificationPermission() async {
    await _invoke<bool>('requestNotificationPermission');
  }

  Future<T?> _invoke<T>(String method) async {
    try {
      return await _channel.invokeMethod<T>(method);
    } on PlatformException catch (error) {
      final message = error.message ?? 'The Android operation failed.';
      if (error.code == 'permission_denied') {
        throw PermissionFailure(message: message, cause: error);
      }
      if (error.code == 'source_unavailable') {
        throw SourceUnavailableFailure(message: message, cause: error);
      }
      throw NativeBridgeFailure(
        message: message,
        cause: error,
        nativeCode: error.code,
      );
    } on MissingPluginException catch (error) {
      throw NativeBridgeFailure(
        message: 'The native Android bridge is unavailable on this platform.',
        cause: error,
        nativeCode: 'missing_plugin',
      );
    }
  }
}
