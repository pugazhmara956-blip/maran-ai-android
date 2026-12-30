"""Windows desktop automation adapter (Phase 5).

Stub: real UI Automation calls need a Windows host and a binding that is not written yet.
The approval gate is in place so nothing can click without an explicit approval.
"""

import platform


class WindowsAutomation:
    def __init__(self) -> None:
        if platform.system() != "Windows":
            raise RuntimeError("Windows UI Automation Windows host-la mattum run aagum")

    def click(self, element_id: str, *, approved: bool) -> None:
        if not approved:
            raise PermissionError("Explicit approval venum")
        raise NotImplementedError("UI Automation binding innum ezhudhala")
