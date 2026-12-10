area: Extension points and API

A Control Panel setting write (`ControlSettingPayload`) caps an option id at 64 characters on the wire, but `ControlSetting.Choice` accepts an option of any length, so an addon's option of 65 or more characters cannot be sent as a `Value.Option`, and encoding one disconnects the sender. Control-tab-settings (PR 43) should send only Steps for choices, or the API caps an option's length (an owner question). (`control-setting-write`, 2026-12-09)
