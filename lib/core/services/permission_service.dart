import 'package:flutter/services.dart';

import '../platform/native_bridge.dart';

/// Provides high-level permission checks.
/// Android storage access is handled by NativeBridge SAF folder selection.
abstract interface class PermissionService {
  Future<bool> get canPostNotifications;
}

final class PlatformPermissionService implements PermissionService {
  PlatformPermissionService({MethodChannel? channel})
    : _channel =
          channel ??
          const MethodChannel('com.juzearth.status_saver/permissions');

  final MethodChannel _channel;

  @override
  Future<bool> get canPostNotifications async {
    try {
      return await _channel.invokeMethod<bool>('canPostNotifications') ?? false;
    } on PlatformException {
      return false;
    } on MissingPluginException {
      return false;
    }
  }
}
