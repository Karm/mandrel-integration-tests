/*
 * Copyright (c) 2026, Red Hat Inc. All rights reserved.
 *
 * See the NOTICE file(s) distributed with this work for additional
 * information regarding copyright ownership.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package monitor_field_offset;

import org.graalvm.nativeimage.hosted.Feature;

public final class WideMonitorOffset {
    private static boolean notified;

    public static void main(String[] args) throws InterruptedException {
        Main495 monitor = new Main495();
        Thread notifier = new Thread(() -> {
            synchronized (monitor) {
                notified = true;
                monitor.notifyAll();
            }
        });
        synchronized (monitor) {
            notifier.start();
            while (!notified) {
                monitor.wait();
            }
        }
        notifier.join();
        System.out.println("Completed wait/notify with a wide monitor offset");
    }

    public static final class CheckOffset implements Feature {
        @Override
        public void beforeCompilation(BeforeCompilationAccess access) {
            int offset;
            try {
                // The public Feature API does not expose the synthetic monitor field.
                // Read the hosted layout from the builder under test, not from a bundled SVM version.
                Object metaAccess = access.getClass().getMethod("getMetaAccess").invoke(access);
                Object type = metaAccess.getClass().getMethod("lookupJavaType", Class.class)
                        .invoke(metaAccess, Main495.class);
                offset = (int) type.getClass().getMethod("getMonitorFieldOffset").invoke(type);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Could not read the native monitor offset for Main495", e);
            }
            if (offset <= Character.MAX_VALUE) {
                throw new IllegalStateException("Expected Main495's monitor offset to exceed 65535 bytes, got " + offset);
            }
            System.out.println("Main495 monitor offset: " + offset);
        }
    }
}
