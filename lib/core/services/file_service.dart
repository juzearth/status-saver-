import '../errors/app_failure.dart';
import '../platform/native_bridge.dart';

/// High-level file operations. Actual file bytes and Android URI handling
/// remain inside the native implementation.
abstract interface class FileService {
  Future<Map<String, Object?>> selectStatusDirectory();
}

final class PlatformFileService implements FileService {
  const PlatformFileService(this._bridge);

  final NativeBridge _bridge;

  @override
  Future<Map<String, Object?>> selectStatusDirectory() async {
    final result = await _bridge.selectStatusDirectory();

    if (result == null) {
      throw const PermissionFailure(message: 'No media source was selected.');
    }

    return result;
  }
}
