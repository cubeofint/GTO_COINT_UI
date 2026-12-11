function initializeCoreMod() {
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');

    var REGISTRATION_OWNER = 'com/coint/blocks/stargate/StargateRegistration';
    var MACHINES_OWNER = 'com/coint/recipes/CointRecipeMachines';

    return {
        'coint_stargate_register': {
            'target': {
                'type': 'CLASS',
                'name': 'com.gtocore.common.data.GTOMachines'
            },
            'transformer': function (classNode) {
                var found = null;
                for (var i = 0; i < classNode.methods.size(); i++) {
                    var method = classNode.methods.get(i);
                    if (method.name === 'init' && method.desc === '()V') {
                        if (found !== null) {
                            throw new Error('Multiple GTOMachines#init()V methods found');
                        }
                        found = method;
                    }
                }
                if (found === null) {
                    throw new Error('Required method not found: GTOMachines#init()V');
                }

                var returns = [];
                for (var insn = found.instructions.getFirst(); insn !== null; insn = insn.getNext()) {
                    if (insn.getOpcode() === Opcodes.RETURN) {
                        returns.push(insn);
                    }
                }
                if (returns.length === 0) {
                    throw new Error('No RETURN in GTOMachines#init()V');
                }
                for (var r = 0; r < returns.length; r++) {
                    // COINT: Recipes GT-style multiblocks (Loom / Chamber / Foundry).
                    found.instructions.insertBefore(
                        returns[r],
                        new MethodInsnNode(
                            Opcodes.INVOKESTATIC,
                            MACHINES_OWNER,
                            'register',
                            '()V',
                            false
                        )
                    );
                    // The Stargate controller stays in the coint_recipes namespace.
                    found.instructions.insertBefore(
                        returns[r],
                        new MethodInsnNode(
                            Opcodes.INVOKESTATIC,
                            REGISTRATION_OWNER,
                            'register',
                            '()V',
                            false
                        )
                    );
                }
                print('[COINT] Stargate registration hook installed into GTOMachines#init()V');
                return classNode;
            }
        }
    };
}
