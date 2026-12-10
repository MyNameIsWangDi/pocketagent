package app

import "testing"

func TestNormalizeRemotePermissions(t *testing.T) {
	got := normalizeRemotePermissions([]string{" interact ", "view", "interact", "invalid", "system"})
	want := map[string]bool{"interact": true, "system": true, "view": true}
	if len(got) != len(want) {
		t.Fatalf("unexpected permissions: %#v", got)
	}
	for _, item := range got {
		if !want[item] {
			t.Fatalf("unexpected permission: %s", item)
		}
	}
	if fallback := normalizeRemotePermissions(nil); len(fallback) != 2 {
		t.Fatalf("default permissions should be view+interact: %#v", fallback)
	}
}

func TestHasRemotePermission(t *testing.T) {
	if !hasRemotePermission([]string{"view"}, "view") {
		t.Fatal("view should allow view")
	}
	if hasRemotePermission([]string{"view"}, "interact") {
		t.Fatal("view must not allow interact")
	}
	if !hasRemotePermission([]string{"system"}, "interact") {
		t.Fatal("system should allow interact")
	}
}

func TestRemoteCommandTypesUseKnownPermissions(t *testing.T) {
	for command, permission := range remoteCommandTypes {
		if !remotePermissions[permission] {
			t.Fatalf("command %s uses unknown permission %s", command, permission)
		}
	}
	if _, ok := remoteCommandTypes["device.tap"]; !ok {
		t.Fatal("device.tap must be registered")
	}
}
