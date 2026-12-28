import { Button } from './ui/Button';

interface DevicePickerProps {
  knownUdids: string[];
  connectedUdid: string | null;
  selectedUdid: string;
  onSelectedChange: (udid: string) => void;
  onPair: () => void;
  pairing: boolean;
  pairDisabled: boolean;
}

export function DevicePicker({
  knownUdids,
  connectedUdid,
  selectedUdid,
  onSelectedChange,
  onPair,
  pairing,
  pairDisabled,
}: DevicePickerProps) {
  return (
    <div>
      <label htmlFor="device-udid-select" className="mb-1.5 block text-[12.5px] font-medium text-muted">
        目标设备
      </label>
      <div className="grid gap-3 sm:grid-cols-[1fr_auto]">
        <select
          id="device-udid-select"
          className="field-input field-select"
          value={selectedUdid}
          onChange={(e) => onSelectedChange(e.target.value)}
        >
          <option value="">{knownUdids.length > 0 ? '请选择已配对设备' : '暂无已配对设备'}</option>
          {knownUdids.map((udid) => (
            <option key={udid} value={udid}>
              {udid}
            </option>
          ))}
        </select>
        <Button variant="ghost" busy={pairing} busyLabel="连接中…" disabled={pairDisabled} onClick={onPair}>
          连接设备
        </Button>
      </div>
      {connectedUdid && (
        <p className="mt-1.5 font-mono text-[11px] text-subtle">
          已连接：<code className="text-muted">{connectedUdid}</code>
        </p>
      )}
    </div>
  );
}
