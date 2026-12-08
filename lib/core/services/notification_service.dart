import '../errors/app_failure.dart';

abstract interface class NotificationService {
  Future<bool> get permissionGranted;

  Future<void> requestPermission();

  Future<void> showNewStatusNotification({
    required String title,
    required String body,
  });
}

final class PlatformNotificationService implements NotificationService {
  const PlatformNotificationService();

  @override
  Future<bool> get permissionGranted async {
    // Native notification permission handling will be implemented after
    // discovery and WorkManager are stable.
    return false;
  }

  @override
  Future<void> requestPermission() async {
    throw const NativeBridgeFailure(
      message: 'Notification permission handling is not implemented yet.',
      nativeCode: 'not_implemented',
    );
  }

  @override
  Future<void> showNewStatusNotification({
    required String title,
    required String body,
  }) async {
    throw const NativeBridgeFailure(
      message: 'Notification creation is not implemented yet.',
      nativeCode: 'not_implemented',
    );
  }
}
